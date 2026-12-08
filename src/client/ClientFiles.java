package client;

import static common.FileProtocol.*;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import javax.swing.SwingUtilities;

/** 기존 채팅 연결로 첨부 파일을 주고받고, 전송 결과를 채팅 창에 알린다. */
final class ClientFiles {
	interface Writer {
		void write(String frame) throws IOException;

		// 작업 시작 시점의 방에서만 파일 데이터를 보낼 수 있도록 송신기를 가져온다.
		default Writer forRoom() { return this; }
	}

	interface Listener {
		void posted(String id, String room, String sender, String name, long size);
		void uploaded(String requestId);
		void failed(String id, String reason);
		void saved(String id, Path destination);
	}

	private final Writer writer;
	private final Listener listener;
	private final AtomicReference<String> activeUpload = new AtomicReference<>();
	private final Map<String, Download> downloads = new ConcurrentHashMap<>();
	private CompletableFuture<Void> cleanup = CompletableFuture.completedFuture(null);

	ClientFiles(Writer writer, Listener listener) {
		this.writer = writer;
		this.listener = listener;
	}

	void upload(String id, Path source) {
		if (!activeUpload.compareAndSet(null, id)) {
			reportError(id, "다른 파일을 전송 중입니다.");
			return;
		}
		Writer roomWriter = writer.forRoom();
		// 파일 읽기와 송신 대기는 별도 스레드에서 처리해 채팅 창이 계속 입력을 받도록 한다.
		Thread.startVirtualThread(() -> sendFile(id, source, roomWriter));
	}

	private void sendFile(String id, Path source, Writer roomWriter) {
		boolean started = false;
		try (InputStream input = Files.newInputStream(source)) {
			String name = source.getFileName().toString();
			long size = Files.size(source);
			if (!validName(name) || size > MAX_BYTES || !Files.isRegularFile(source)) {
				throw new IOException("5 MiB 이하의 일반 파일을 선택하세요.");
			}
			if (!id.equals(activeUpload.get())) return;
			roomWriter.write("FileStart/" + id + "/" + encodeText(name) + "/" + size);
			started = true;
			// 파일 전체를 메모리에 올리지 않고 한 조각씩 읽는다. 끝까지 보낸 크기는 처음 알린 크기와 같아야 한다.
			byte[] buffer = new byte[CHUNK_BYTES];
			long sent = 0;
			int count;
			while ((count = input.read(buffer)) != -1) {
				if (!id.equals(activeUpload.get())) return;
				sent += count;
				if (sent > size) throw new IOException("전송 중 파일 크기가 변경되었습니다.");
				roomWriter.write("FileChunk/" + id + "/" + encodeChunk(buffer, count));
			}
			if (sent != size) throw new IOException("전송 중 파일 크기가 변경되었습니다.");
			if (id.equals(activeUpload.get())) roomWriter.write("FileEnd/" + id);
		} catch (IOException | SecurityException e) {
			if (started) {
				try { roomWriter.write("FileAbort/" + id); } catch (IOException ignored) { /* 연결 종료 */ }
			}
			if (finishUpload(id)) reportError(id, "파일을 보내지 못했습니다. " + e.getMessage());
		}
	}

	// 서버에서 받은 ID는 문자열 값으로 확인하고, compareAndSet에는 실제로 저장된 참조를 넘긴다.
	private boolean finishUpload(String id) {
		String current = activeUpload.get();
		return id.equals(current) && activeUpload.compareAndSet(current, null);
	}

	void download(String id, long size, Path destination, boolean replace) {
		Path target = destination.toAbsolutePath();
		Download d = new Download(target, size, replace);
		if (downloads.putIfAbsent(id, d) != null) {
			reportError(id, "이 파일을 이미 다운로드 중입니다.");
			return;
		}
		Writer roomWriter = writer.forRoom();
		Thread.startVirtualThread(() -> {
			synchronized (d) {
				if (d.discarded) {
					downloads.remove(id, d); // 요청 전 취소됐으므로 서버의 완료 응답을 기다릴 필요가 없다.
					return;
				}
				try {
					// 선택한 폴더에 임시 파일을 열 수 있을 때만 서버에 다운로드를 요청한다.
					d.part = Files.createTempFile(target.getParent(), ".chat-", ".part");
					d.output = Files.newOutputStream(d.part);
					roomWriter.write("FileGet/" + id);
				} catch (IOException | RuntimeException e) {
					boolean notify = !d.discarded;
					d.discard();
					downloads.remove(id, d);
					if (notify) reportError(id, "다운로드를 시작하지 못했습니다. " + e.getMessage());
				}
			}
		});
	}

	/** 채팅 수신 스레드에서 파일 명령을 먼저 처리하고, 채팅 창 갱신은 Swing 스레드에 맡긴다. */
	boolean receive(String frame) {
		if (!frame.startsWith("File")) return false;
		String[] fields = frame.split("/", -1);
		if (fields.length < 2 || !validId(fields[1])) return true;
		String id = fields[1];
		switch (fields[0]) {
		case "FilePosted":
			if (fields.length == 6) {
				try {
					String room = decodeText(fields[2]), sender = decodeText(fields[3]);
					String name = decodeText(fields[4]);
					long size = Long.parseLong(fields[5]);
					if (validName(name) && size >= 0 && size <= MAX_BYTES) {
						SwingUtilities.invokeLater(() -> listener.posted(id, room, sender, name, size));
					}
				} catch (IllegalArgumentException ignored) { /* 잘못된 첨부 정보는 표시하지 않음 */ }
			}
			break;
		case "FileUploaded":
			// 현재 파일의 완료 응답이 오면 채팅 창에서 대기 중인 다음 첨부를 시작할 수 있다.
			if (finishUpload(id)) SwingUtilities.invokeLater(() -> listener.uploaded(id));
			break;
		case "FileError":
			String reason = fields.length > 2 ? fields[2] : "파일 전송에 실패했습니다.";
			Download failed = downloads.remove(id);
			boolean notify = finishUpload(id);
			if (failed != null) {
				synchronized (failed) {
					notify |= !failed.discarded;
					failed.discard();
				}
			}
			if (notify) reportError(id, reason);
			break;
		case "FileData":
		case "FileDone":
			receiveDownload(id, fields);
			break;
		default:
			return false;
		}
		return true;
	}

	private void receiveDownload(String id, String[] fields) {
		boolean done = fields[0].equals("FileDone");
		Download d = downloads.get(id);
		if (d == null) return;
		synchronized (d) {
			try {
				if (d.discarded) return;
				if (!done) {
					if (fields.length != 3) throw new IOException("파일 조각을 읽을 수 없습니다.");
					byte[] bytes = decodeChunk(fields[2]);
					if (d.received + bytes.length > d.size) throw new IOException("예정된 파일 크기를 초과했습니다.");
					d.output.write(bytes);
					d.received += bytes.length;
					return;
				}
				// 서버가 예고한 크기만큼 모두 받은 후에만 임시 파일을 사용자가 고른 이름으로 옮긴다.
				if (d.received != d.size) throw new IOException("파일을 끝까지 받지 못했습니다.");
				d.output.close();
				if (d.replace) {
					// 기존 파일은 한 번에 교체한다. 이를 지원하지 않는 위치에서는 원본을 보존하고 오류를 알린다.
					Files.move(d.part, d.target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
				} else {
					Files.move(d.part, d.target);
				}
				SwingUtilities.invokeLater(() -> listener.saved(id, d.target));
			} catch (AtomicMoveNotSupportedException e) {
				d.discard();
				reportError(id, "이 위치에서는 기존 파일을 안전하게 바꿀 수 없습니다. 다른 이름으로 저장해 주세요.");
			} catch (IOException | RuntimeException e) {
				d.discard();
				reportError(id, "파일을 저장하지 못했습니다. " + e.getMessage());
			} finally {
				if (done) downloads.remove(id, d);
			}
		}
	}

	synchronized CompletableFuture<Void> clear() {
		activeUpload.set(null);
		List<Download> pending = List.copyOf(downloads.values());
		for (Download d : pending) d.discarded = true;
		if (!pending.isEmpty()) {
			// 퇴장 시 수신을 먼저 중단하고, 스트림을 닫고 임시 파일을 지우는 작업은 백그라운드에서 한다.
			cleanup = cleanup.thenRunAsync(() -> {
				for (Download d : pending) {
					synchronized (d) { d.discard(); }
				}
			}, Thread::startVirtualThread);
		}
		return cleanup;
	}

	private void reportError(String id, String reason) {
		SwingUtilities.invokeLater(() -> listener.failed(id, reason));
	}

	private static final class Download {
		final Path target;
		final long size;
		final boolean replace;
		Path part;
		OutputStream output;
		long received;
		volatile boolean discarded;

		Download(Path target, long size, boolean replace) {
			this.target = target;
			this.size = size;
			this.replace = replace;
		}

		void discard() {
			discarded = true;
			try { if (output != null) output.close(); } catch (IOException ignored) { }
			try { if (part != null) Files.deleteIfExists(part); } catch (IOException ignored) { }
		}
	}
}
