package server;

import common.FileProtocol;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;

/** 한 연결의 출력 순서를 정한다. 소켓 쓰기는 큐를 잠그지 않은 상태에서 수행한다. */
final class ClientOutbox {
	private record Download(String id, InputStream input) {
		void close() {
			try { input.close(); }
			catch (IOException e) { System.err.println("다운로드 파일 닫기 실패: " + e.getMessage()); }
		}
	}

	private final ArrayDeque<String> messages = new ArrayDeque<>();
	private final ArrayDeque<Download> downloads = new ArrayDeque<>();
	private int queuedChars;
	private boolean closed;

	synchronized boolean offer(String message) {
		// 장시간 읽지 않는 연결 하나가 서버의 메모리를 모두 사용하지 않도록 한다.
		if (closed || queuedChars + message.length() > 2 * 1024 * 1024) return false;
		enqueue(message);
		return true;
	}

	private void enqueue(String message) {
		messages.addLast(message);
		queuedChars += message.length();
		notifyAll();
	}

	synchronized void download(String id, Path path) throws IOException {
		for (Download download : downloads) if (download.id().equals(id)) return;
		if (closed || downloads.size() >= 16) throw new IOException("다운로드 대기열이 가득 찼습니다.");
		downloads.addLast(new Download(id, Files.newInputStream(path)));
		notifyAll();
	}

	// 단일 출력 스레드만 호출한다. 매 조각 사이에 대기 중인 채팅과 방 알림부터 보낸다.
	String nextFrame(byte[] buffer) throws InterruptedException {
		while (true) {
			Download current;
			synchronized (this) {
				while (!closed && messages.isEmpty() && downloads.isEmpty()) wait();
				if (closed) return null;
				if (!messages.isEmpty()) {
					String message = messages.removeFirst();
					queuedChars -= message.length();
					return message;
				}
				current = downloads.getFirst();
			}

			// 디스크에서 한 조각을 읽는 동안에도 다른 스레드가 채팅을 대기열에 넣거나 퇴장을 처리할 수 있다.
			int count;
			String frame;
			try {
				count = current.input().read(buffer);
				frame = count < 0 ? "FileDone/" + current.id()
						: "FileData/" + current.id() + "/" + FileProtocol.encodeChunk(buffer, count);
			} catch (IOException e) {
				count = -1;
				frame = "FileError/" + current.id() + "/파일을 읽을 수 없습니다.";
			}
			synchronized (this) {
				if (downloads.peekFirst() != current) continue; // 읽는 사이 퇴장한 경우
				if (count < 0) downloads.removeFirst().close();
				return frame;
			}
		}
	}

	// 퇴장으로 중단된 각 다운로드에 오류를 보내 클라이언트가 부분적으로 받은 파일을 정리하게 한다.
	synchronized void leaveRoom() {
		for (Download download : downloads) {
			download.close();
			enqueue("FileError/" + download.id() + "/채팅방에서 나가 다운로드가 중단되었습니다.");
		}
		downloads.clear();
	}

	synchronized void close() {
		closed = true;
		for (Download download : downloads) download.close();
		downloads.clear();
		messages.clear();
		queuedChars = 0;
		notifyAll();
	}
}
