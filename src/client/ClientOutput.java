package client;

import java.io.IOException;
import java.io.InterruptedIOException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;

/** 하나의 송신 스레드가 채팅 명령과 파일 조각을 큐에 들어온 순서대로 같은 소켓에 쓴다. */
final class ClientOutput implements ClientFiles.Writer {
	private final ClientFiles.Writer sink;
	private final ExecutorService writer =
			Executors.newSingleThreadExecutor(Thread.ofVirtual().name("chat-output").factory());
	private volatile long roomEpoch;
	private volatile boolean closed;

	ClientOutput(ClientFiles.Writer sink) {
		this.sink = sink;
	}

	void send(String frame, Runnable success, Consumer<IOException> failure) throws IOException {
		// 채팅 창은 명령을 큐에 넣고 바로 돌아간다. 송신 결과는 콜백으로 알린다.
		try {
			writer.execute(() -> {
				try {
					emit(frame);
					success.run();
				} catch (IOException e) {
					failure.accept(e);
				}
			});
		} catch (RejectedExecutionException e) {
			throw new IOException("연결이 종료되었습니다.", e);
		}
	}

	@Override public ClientFiles.Writer forRoom() {
		// 같은 이름의 방에 다시 들어와도 이전에 시작한 전송을 구별할 수 있도록 현재 번호를 기억한다.
		long epoch = roomEpoch;
		return frame -> write(frame, epoch);
	}

	@Override public void write(String frame) throws IOException {
		write(frame, roomEpoch);
	}

	private void write(String frame, long epoch) throws IOException {
		try {
			// 한 조각의 쓰기가 끝나야 다음 조각이 들어와 채팅과 퇴장 명령이 끼어들 수 있다.
			Future<Void> sent = writer.submit(() -> {
				if (epoch != roomEpoch) throw new IOException("이미 퇴장한 방입니다.");
				emit(frame);
				return null;
			});
			sent.get();
		} catch (RejectedExecutionException e) {
			throw new IOException("연결이 종료되었습니다.", e);
		} catch (ExecutionException e) {
			if (e.getCause() instanceof IOException failure) throw failure;
			throw new IOException("메시지를 보낼 수 없습니다.", e.getCause());
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new InterruptedIOException("전송 대기가 중단되었습니다.");
		}
	}

	private void emit(String frame) throws IOException {
		if (closed) throw new IOException("연결이 종료되었습니다.");
		sink.write(frame);
	}

	// 퇴장할 때 번호를 바꾸면 큐에 남아 있던 이전 방의 파일 조각은 소켓에 쓰기 전에 걸러진다.
	void leaveRoom() {
		roomEpoch++;
	}

	void close() {
		closed = true;
		leaveRoom();
		writer.shutdown(); // 이미 큐에 들어간 작업은 종료 상태를 확인하고 기다리던 호출자에게 오류를 돌려준다.
	}
}
