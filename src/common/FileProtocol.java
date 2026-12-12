package common;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;
import java.util.UUID;

/** 클라이언트와 서버가 기존 채팅 연결에서 파일을 주고받을 때 쓰는 공통 규칙. */
public final class FileProtocol {
	public static final int MAX_BYTES = 5 * 1024 * 1024; // 첨부 파일 한 개의 최대 크기
	// 12 KiB씩 나누면 Base64로 인코딩한 조각과 명령을 writeUTF 한 번에 담을 수 있다.
	public static final int CHUNK_BYTES = 12 * 1024;
	// URL용 Base64에는 필드 구분자인 '/'가 없어 한글 파일명과 바이너리 조각을 같은 형식으로 보낸다.
	private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
	private static final Base64.Decoder DECODER = Base64.getUrlDecoder();

	private FileProtocol() {}

	public static String encodeText(String value) {
		return ENCODER.encodeToString(value.getBytes(StandardCharsets.UTF_8));
	}

	public static String decodeText(String value) {
		return new String(DECODER.decode(value), StandardCharsets.UTF_8);
	}

	public static String encodeChunk(byte[] buffer, int length) {
		if (length <= 0 || length > CHUNK_BYTES || length > buffer.length) {
			throw new IllegalArgumentException("잘못된 파일 조각 크기입니다.");
		}
		return ENCODER.encodeToString(length == buffer.length ? buffer : Arrays.copyOf(buffer, length));
	}

	public static byte[] decodeChunk(String text) {
		if (text.isEmpty() || text.length() > CHUNK_BYTES / 3 * 4) {
			throw new IllegalArgumentException("잘못된 파일 조각 크기입니다.");
		}
		return DECODER.decode(text);
	}

	// 첨부 이름은 경로 구분자나 Windows 예약 이름을 포함하지 않는 파일명이어야 한다.
	public static boolean validName(String name) {
		if (name == null || name.isBlank() || name.length() > 255 || name.endsWith(".") || name.endsWith(" ")) {
			return false;
		}
		return name.chars().noneMatch(c -> Character.isISOControl(c) || "<>:\"/\\|?*".indexOf(c) >= 0)
				&& !name.matches("(?i)(CON|PRN|AUX|NUL|COM[1-9¹²³]|LPT[1-9¹²³])(\\..*)?");
	}

	public static boolean validId(String id) {
		try {
			return id != null && UUID.fromString(id).toString().equals(id);
		} catch (IllegalArgumentException e) {
			return false;
		}
	}
}
