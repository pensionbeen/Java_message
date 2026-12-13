package client;

import java.awt.Cursor;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.Rectangle2D;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.IOException;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.UUID;
import java.util.Vector;
import java.util.concurrent.CompletableFuture;

import javax.swing.JFileChooser;
import javax.swing.JOptionPane;
import javax.swing.JTextPane;
import javax.swing.SwingUtilities;
import javax.swing.text.BadLocationException;
import javax.swing.text.Position;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

import GUI.ClientChatFrame;
import GUI.ClientLoginFrame;
import GUI.PaperTheme;
import common.FileProtocol;

public class Client2025 implements ClientFiles.Listener {
	private final ClientLoginFrame loginGUI = new ClientLoginFrame();
	private final ClientChatFrame chatGUI = new ClientChatFrame();
	private final JTextPane chatArea = chatGUI.transcript();
	private String serverIP;
	private int serverPort;
	private String clientID;
	private String uploadId;
	private final ClientOutput outgoing = new ClientOutput(frame -> this.dos.writeUTF(frame));
	private final ClientFiles files = new ClientFiles(outgoing, this);

	private record FileLink(String id, String room, String name, long size) {}

	// 클라이언트 관리
	private Vector<String> clientVC = new Vector<>(); // 전체 접속자 ID 목록
	private Vector<String> roomClientVC = new Vector<>(); // 채팅방 이름 목록
	private String myRoomID = ""; // 현재 클라이언트가 참여한 채팅방 ID

	// network 변수
	private Socket socket; // 서버 연결 소켓
	private DataInputStream dis; // 서버로부터 데이터를 읽어오는 스트림
	private DataOutputStream dos; // 서버로 데이터를 보내는 스트림

	// 기타
	private boolean socketEstablished = false; // 소켓 연결 성공 여부 플래그

	public Client2025() {
		chatArea.setFont(PaperTheme.BODY);
		addActionListeners();
		updateAttachmentControls();
		loginGUI.setVisible(true);
	}

	private void addActionListeners() {
		loginGUI.loginButton().addActionListener(event -> connectToServer());
		chatGUI.noteButton().addActionListener(event -> handleNoteSendButtonClick());
		chatGUI.joinRoomButton().addActionListener(event -> handleJoinRoomButtonClick());
		chatGUI.createRoomButton().addActionListener(event -> handleCreateRoomButtonClick());
		chatGUI.sendButton().addActionListener(event -> handleSendButtonClick());
		chatGUI.messageField().addActionListener(event -> handleSendButtonClick());
		chatGUI.leaveRoomButton().addActionListener(event -> handleExitRoomButtonClick());
		chatGUI.disconnectButton().addActionListener(event -> handleClientExitButtonClick());
		chatGUI.addWindowListener(new WindowAdapter() {
			@Override public void windowClosing(WindowEvent event) {
				handleClientExitButtonClick();
			}
		});

		chatGUI.attachButton().addActionListener(event -> chooseAttachment());
		chatGUI.removeAttachmentButton().addActionListener(event -> {
			int index = chatGUI.attachmentList().getSelectedIndex();
			if (index < 0 || uploadId != null) return;
			chatGUI.attachments().removeElementAt(index);
			updateAttachmentControls();
		});

		MouseAdapter fileClicks = new MouseAdapter() {
			@Override public void mouseMoved(MouseEvent event) {
				int cursor = fileAt(event.getPoint()) == null ? Cursor.TEXT_CURSOR : Cursor.HAND_CURSOR;
				chatArea.setCursor(Cursor.getPredefinedCursor(cursor));
			}
			@Override public void mouseClicked(MouseEvent event) {
				if (SwingUtilities.isLeftMouseButton(event) && event.getClickCount() == 1) {
					FileLink link = fileAt(event.getPoint());
					if (link != null) chooseSaveLocation(link);
				}
			}
		};
		chatArea.addMouseListener(fileClicks);
		chatArea.addMouseMotionListener(fileClicks);
	}

	// 서버 연결 시도
	public void connectToServer() {
		if (!socketEstablished) { // 이미 연결되지 않았을 경우에만 시도
			try {
				serverIP = loginGUI.serverIp().getText().trim();
				serverPort = Integer.parseInt(loginGUI.serverPort().getText().trim());
				socket = new Socket(serverIP, serverPort); // 서버에 소켓 연결 시도

				dis = new DataInputStream(socket.getInputStream()); // 입력 스트림 생성
				dos = new DataOutputStream(socket.getOutputStream()); // 출력 스트림 생성
				socketEstablished = true; // 연결 성공 플래그 설정

				sendMyClientID(); // 클라이언트 ID 서버로 전송
			} catch (NumberFormatException e) {
				JOptionPane.showMessageDialog(loginGUI, "잘못된 포트 번호입니다.", "오류", JOptionPane.ERROR_MESSAGE);
			} catch (IOException e) {
				JOptionPane.showMessageDialog(loginGUI, "서버에 연결할 수 없습니다. IP와 포트 번호를 확인하세요.", "연결 오류",
						JOptionPane.ERROR_MESSAGE);
			}
		}
	}

	// 클라이언트 ID 서버로 전송 및 중복 ID 처리
	void sendMyClientID() {
		clientID = loginGUI.clientId().getText().trim();
		try {
			outgoing.write(clientID); // 로그인 시점에는 아직 파일 전송이 없다.
			String msg = dis.readUTF();
			if ("DuplicateClientID".equals(msg)) {
				JOptionPane.showMessageDialog(loginGUI, "이미 사용중인 ID입니다.", "중복 ID", JOptionPane.ERROR_MESSAGE);
				loginGUI.clientId().setText("");
				loginGUI.clientId().requestFocus();
				socketEstablished = false;
				closeSocket();
				System.exit(0); // 애플리케이션 종료
			} else if ("GoodClientID".equals(msg)) {
				InitializeAndRecvMsg();
			}
		} catch (IOException e) {
			closeSocket();
			socketEstablished = false;
			showErrorMessage("서버와 로그인 정보를 교환하지 못했습니다.", "통신 오류");
		}
	}

	// 메인 GUI 표시 및 메시지 수신 스레드 시작
	void InitializeAndRecvMsg() {
		chatGUI.setVisible(true);
		loginGUI.setVisible(false);

		clientVC.add(clientID); // 접속자 목록에 본인 ID 추가
		chatGUI.setTitle("Java Message · " + clientID);

		// 서버로부터 메시지를 계속 수신하는 별도 스레드 시작
		new Thread(new Runnable() {
			@Override
			public void run() {
				try {
					while (true) {
						String msg = dis.readUTF();
						// 파일 조각은 수신 스레드에서 처리하고, 일반 채팅의 화면 갱신은 Swing 스레드에 맡긴다.
						if (!files.receive(msg)) {
							System.out.println("서버로부터 받은 메시지: " + msg);
							SwingUtilities.invokeLater(() -> parseMsg(msg));
						}
					}
				} catch (IOException e) {
					SwingUtilities.invokeLater(() -> handleServerShutdown());
				}
			}
		}).start();
	}

	// 서버로 메시지 전송
	boolean sendMsg(String msg) {
		return sendMsg(msg, null, null);
	}

	private boolean sendMsg(String msg, Runnable onSent, Runnable onFailure) {
		try {
			outgoing.send(msg, () -> {
				if (onSent != null) SwingUtilities.invokeLater(onSent);
			}, e -> SwingUtilities.invokeLater(() -> {
				if (!socketEstablished) return;
				if (onFailure != null) onFailure.run();
				showErrorMessage("메시지를 보내지 못했습니다. " + e.getMessage(), "전송 오류");
			}));
			return true;
		} catch (IOException e) {
			if (onFailure != null) onFailure.run();
			showErrorMessage("메시지를 보내지 못했습니다. " + e.getMessage(), "전송 오류");
			return false;
		}
	}

	// 수신한 메시지 파싱 및 프로토콜 처리
	void parseMsg(String msg) {
		String[] fields = msg.split("/", 3);
		if (fields.length < 2) return;
		String protocol = fields[0];
		String message = fields[1];

		// 프로토콜 종류에 따라 분기 처리
		switch (protocol) {
		case "NewClient":
		case "OldClient":
			addClientToList(message); // 새 클라이언트 또는 기존 클라이언트 목록 추가
			break;

		case "Note": // 쪽지 처리
			if (fields.length == 3) showMessageBox(fields[2], message + "님으로부터 쪽지");
			break;

		case "CreateRoom":
			handleCreateRoom(message); // 방 생성 성공 처리
			break;

		case "NewRoom":
		case "OldRoom": // 방 목록 업데이트
			handleAddRoomJlist(message); // 새 방 또는 기존 방 목록 추가
			break;

		case "CreateRoomFail": // 방 생성 실패 처리
			showErrorMessage("방 만들기 실패", "알림"); // 오류 메시지 표시
			break;

		case "JoinRoomMsg": // 방 참여/탈퇴 알림 메시지 처리
			if (fields.length == 3) appendToChatArea(message + ": " + fields[2]);
			break;

		case "JoinRoom":
			handleJoinRoom(message); // 방 참여 성공 처리
			break;

		case "SendMsg": // 채팅 메시지 수신 처리
			if (fields.length == 3) chatGUI.appendMessage(message, fields[2], message.equals(clientID));
			break;

		case "ClientJlistUpdate": // 클라이언트 목록 갱신 요청 처리
			refreshClientJList(); // 클라이언트 목록 디스플레이 갱신
			break;

		case "RoomJlistUpdate": // 방 목록 갱신 요청 처리
			System.out.println("채팅방 목록 갱신");
			refreshRoomJlist(); // 방 목록 디스플레이 갱신
			break;

		case "ClientExit":
			removeClientFromJlist(message); // 클라이언트 퇴장 처리 (목록에서 제거)
			break;

		case "ServerShutdown":
			handleServerShutdown(); // 서버 종료 알림 처리
			break;

		case "RoomOut":
			handleRoomOut(message); // 방 삭제 처리 (방 목록에서 제거)
			break;

		case "ExitRoomMsg": // 다른 클라이언트의 방 탈퇴 메시지 처리
			if (fields.length == 3) appendToChatArea(message + ": " + fields[2]);
			break;

		default:
			break; // 처리되지 않은 프로토콜 무시
		}
	}

	private void showMessageBox(String msg, String title) {
		JOptionPane.showMessageDialog(chatGUI, msg, title, JOptionPane.PLAIN_MESSAGE);
	}

	// 클라이언트 목록(Vector)에 ID 추가
	private void addClientToList(String clientID) {
		clientVC.add(clientID);
	}

	// 클라이언트 JList 화면 갱신
	private void refreshClientJList() {
		chatGUI.clientList().setListData(clientVC);
	}

	// 방 생성 성공 시 처리
	private void handleCreateRoom(String roomName) {
		myRoomID = roomName; // 현재 방 이름 설정
		chatArea.setText("");
		updateAttachmentControls();
		chatGUI.setRoom(myRoomID, !roomClientVC.isEmpty());
		appendToChatArea(clientID + "님이 " + myRoomID + " 방을 생성하고 가입했습니다.\n"); // 채팅창에 알림 추가
	}

	// 방 목록(Vector)에 방 이름 추가 및 참여 버튼 활성화
	private void handleAddRoomJlist(String roomName) {
		roomClientVC.add(roomName);
		chatGUI.setRoom(myRoomID, true);
		chatGUI.roomList().setListData(roomClientVC); // 방 목록 화면 갱신
	}

	// 방 JList 화면 갱신
	private void refreshRoomJlist() {
		chatGUI.roomList().setListData(roomClientVC);
	}

	// 방 참여 성공 시 처리
	private void handleJoinRoom(String roomName) {
		myRoomID = roomName; // 현재 방 이름 설정
		chatArea.setText("");
		updateAttachmentControls();
		chatGUI.setRoom(myRoomID, !roomClientVC.isEmpty());
		appendToChatArea(clientID + "님이 " + myRoomID + " 방에 참여했습니다.\n"); // 채팅창에 알림 추가
		showInfoMessage("채팅방 참여 성공", "알림"); // 성공 메시지 표시
	}

	// 클라이언트 목록(Vector)에서 ID 제거
	private void removeClientFromJlist(String clientID) {
		clientVC.remove(clientID);
	}

	// 서버 종료 시 처리
	private void handleServerShutdown() {
		if (!socketEstablished) return;
		disconnectClient(true);
	}

	// 서버에서 방이 삭제되었을 때 처리
	private void handleRoomOut(String roomName) {
		roomClientVC.remove(roomName); // 방 목록에서 지정된 방 제거
		chatGUI.setRoom(myRoomID, !roomClientVC.isEmpty());
	}

	private void showErrorMessage(String message, String title) {
		JOptionPane.showMessageDialog(chatGUI.isVisible() ? chatGUI : loginGUI,
				message, title, JOptionPane.ERROR_MESSAGE);
	}

	// 채팅창에 메시지 추가.
	private void appendToChatArea(String message) {
		chatGUI.appendTranscript(message + "\n", null);
	}

	// 정보 메시지 박스 표시
	private void showInfoMessage(String message, String title) {
		JOptionPane.showMessageDialog(chatGUI, message, title, JOptionPane.INFORMATION_MESSAGE);
	}

	// 쪽지 보내기 버튼 클릭 처리
	public void handleNoteSendButtonClick() {
		String dstClient = chatGUI.clientList().getSelectedValue(); // JList에서 선택된 클라이언트 ID
		if (dstClient == null) {
			showErrorMessage("쪽지를 보낼 대상을 선택", "오류");
			return;
		}
		if (dstClient.equals(clientID)) {
			showErrorMessage("자기 자신에게는 쪽지를 보낼 수 없다.", "오류");
			return;
		}

		String note = JOptionPane.showInputDialog(chatGUI, "보낼 메시지:");
		if (note != null && !note.trim().isEmpty()) {
			sendMsg("Note/" + dstClient + "/" + note); // 서버로 쪽지 프로토콜 전송
			System.out.println("수신자: " + dstClient + " | 전송 노트: " + note);
		}
	}

	// 방 만들기 버튼 클릭 처리
	private void handleCreateRoomButtonClick() {
		System.out.println("방 만들기 버튼 클릭됨");

		String roomName = JOptionPane.showInputDialog(chatGUI, "채팅방 이름 입력:");
		if (roomName == null || roomName.trim().isEmpty()) {
			System.out.println("방 생성 취소 또는 이름 미입력");
			return;
		}
		sendMsg("CreateRoom/" + roomName.trim()); // 서버로 방 생성 요청 프로토콜 전송
	}

	// 채팅방 참여 버튼 클릭 처리
	private void handleJoinRoomButtonClick() {
		System.out.println("채팅방 참여 버튼 클릭됨");
		String roomName = chatGUI.roomList().getSelectedValue(); // JList에서 선택된 방 이름
		if (roomName != null) {
			sendMsg("JoinRoom/" + roomName); // 서버로 방 참여 요청 프로토콜 전송
		} else {
			showErrorMessage("참여할 채팅방을 선택해주세요.", "오류");
		}
	}

	// 전송 버튼과 Enter가 공유하는 처리다. 글을 함께 보내면 글을 소켓에 쓴 뒤 첫 파일을 보낸다.
	private void handleSendButtonClick() {
		if (myRoomID.isEmpty()) return;
		String room = myRoomID;
		String id = reserveNextFile();
		String message = chatGUI.messageField().getText().trim();
		if (message.isEmpty()) {
			uploadReservedFile(id);
		} else {
			Runnable restoreDraft = () -> {
				if (!room.equals(myRoomID)) return;
				if (chatGUI.messageField().getText().isEmpty()) chatGUI.messageField().setText(message);
				else if (!chatGUI.messageField().getText().equals(message)) appendToChatArea("전송 실패: " + message);
				if (id != null && id.equals(uploadId)) {
					uploadId = null;
					updateAttachmentControls();
				}
			};
			if (!sendMsg("SendMsg/" + room + "/" + message, () -> uploadReservedFile(id), restoreDraft)) return;
			chatGUI.messageField().setText("");
		}
		chatGUI.messageField().requestFocusInWindow();
	}

	private String reserveNextFile() {
		// 전송 중 다시 Enter를 눌러도 같은 파일의 업로드가 두 번 시작되지 않게 한다.
		if (uploadId != null || chatGUI.attachments().getSize() == 0) return null;
		uploadId = UUID.randomUUID().toString();
		chatGUI.attachmentList().setSelectedIndex(0);
		updateAttachmentControls();
		return uploadId;
	}

	private void uploadReservedFile(String id) {
		if (id != null && id.equals(uploadId) && socketEstablished) {
			files.upload(id, chatGUI.attachments().getElementAt(0));
		}
	}

	JFileChooser createFileChooser() {
		JFileChooser chooser = new JFileChooser();
		chooser.setFileSelectionMode(JFileChooser.FILES_ONLY);
		return chooser;
	}

	private void chooseAttachment() {
		JFileChooser chooser = createFileChooser();
		chooser.setMultiSelectionEnabled(true);
		chooser.setDialogTitle("첨부할 파일 선택 (여러 개 선택 가능, 파일당 최대 5 MiB)");
		if (chooser.showOpenDialog(chatGUI) != JFileChooser.APPROVE_OPTION) return;
		File[] selected = chooser.getSelectedFiles();
		if (selected.length == 0 && chooser.getSelectedFile() != null) {
			selected = new File[] { chooser.getSelectedFile() };
		}
		// 이번에 고른 파일을 모두 검사한 뒤 추가해야 오류가 나도 기존 첨부 목록이 그대로 남는다.
		for (File file : selected) {
			Path source = file.toPath();
			try {
				if (!Files.isRegularFile(source) || !Files.isReadable(source)
						|| !FileProtocol.validName(file.getName())) {
					showErrorMessage("첨부할 수 없는 파일입니다: " + file.getName(), "파일 첨부");
					return;
				}
				if (Files.size(source) > FileProtocol.MAX_BYTES) {
					showErrorMessage("파일당 최대 5 MiB까지 첨부할 수 있습니다: " + file.getName(), "파일 첨부");
					return;
				}
			} catch (IOException | SecurityException e) {
				showErrorMessage("파일을 읽을 수 없습니다: " + file.getName(), "파일 첨부");
				return;
			}
		}
		for (File file : selected) {
			Path path = file.toPath().toAbsolutePath().normalize();
			// 이름이 같아도 경로가 다르면 별개의 첨부로 취급한다.
			if (chatGUI.attachments().getIndexOf(path) < 0) chatGUI.attachments().addElement(path);
		}
		updateAttachmentControls();
		chatGUI.messageField().requestFocusInWindow();
	}

	private void updateAttachmentControls() {
		chatGUI.showAttachments(!myRoomID.isEmpty(), uploadId != null);
	}

	@Override public void posted(String id, String room, String sender, String name, long size) {
		if (!room.equals(myRoomID)) return;
		SimpleAttributeSet linkStyle = new SimpleAttributeSet();
		StyleConstants.setForeground(linkStyle, chatGUI.attachmentLinkColor());
		StyleConstants.setUnderline(linkStyle, true);
		// 파일 이름과 받기 링크는 같은 첨부 ID를 사용한다.
		linkStyle.addAttribute(FileLink.class, new FileLink(id, room, name, size));
		chatGUI.appendTranscript(sender + ": 📎 ", null);
		chatGUI.appendTranscript(name, linkStyle);
		String displaySize = size < 1024 ? size + " B" : String.format("%.1f KiB", size / 1024.0);
		chatGUI.appendTranscript(" (" + displaySize + ")  ", null);
		chatGUI.appendTranscript("[받기]", linkStyle);
		chatGUI.appendTranscript("\n", null);
	}

	// viewToModel2D는 가장 가까운 삽입 위치를 반환하므로 실제 글자 범위도 검사한다.
	private FileLink fileAt(Point point) {
		int nearest = chatArea.viewToModel2D(point);
		StyledDocument document = chatArea.getStyledDocument();
		for (int pos = Math.max(0, nearest - 1); pos <= nearest && pos < document.getLength(); pos++) {
			Object value = document.getCharacterElement(pos).getAttributes().getAttribute(FileLink.class);
			if (!(value instanceof FileLink link) || !link.room().equals(myRoomID)) continue;
			try {
				Rectangle2D start = chatArea.getUI().modelToView2D(chatArea, pos, Position.Bias.Forward);
				Rectangle2D end = chatArea.getUI().modelToView2D(chatArea, pos + 1, Position.Bias.Backward);
				if (start != null && end != null && start.createUnion(end).contains(point)) return link;
			} catch (BadLocationException e) {
				return null;
			}
		}
		return null;
	}

	private void chooseSaveLocation(FileLink link) {
		JFileChooser chooser = createFileChooser();
		chooser.setDialogTitle("파일 저장 위치 선택");
		chooser.setSelectedFile(new File(link.name()));
		// 저장 위치 선택을 취소하면 아래의 다운로드 요청까지 진행하지 않는다.
		if (chooser.showSaveDialog(chatGUI) != JFileChooser.APPROVE_OPTION) return;
		Path destination = chooser.getSelectedFile().toPath().toAbsolutePath();
		if (Files.isDirectory(destination)) {
			showErrorMessage("폴더 대신 파일 이름을 선택해 주세요.", "파일 저장");
			return;
		}
		boolean replace = Files.exists(destination, LinkOption.NOFOLLOW_LINKS);
		if (replace && JOptionPane.showConfirmDialog(chatGUI, "기존 파일을 바꿀까요?\n" + destination,
				"파일 저장", JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
		if (link.room().equals(myRoomID)) files.download(link.id(), link.size(), destination, replace);
	}

	@Override public void uploaded(String requestId) {
		if (requestId.equals(uploadId)) {
			uploadId = null;
			// 서버가 완료를 확인한 파일만 빼고, 다음 파일에 새 전송 ID를 부여한다.
			chatGUI.attachments().removeElementAt(0);
			if (chatGUI.attachments().getSize() == 0) updateAttachmentControls();
			else uploadReservedFile(reserveNextFile());
		}
	}

	@Override public void failed(String id, String reason) {
		if (id.equals(uploadId)) {
			// 실패한 파일을 목록 맨 앞에 남겨 다음 전송에서 이 파일부터 재시도한다.
			uploadId = null;
			updateAttachmentControls();
			appendToChatArea(chatGUI.attachments().getElementAt(0).getFileName() + " 전송 실패: " + reason
					+ "\n남은 파일을 다시 보내려면 전송을 누르세요.");
			return;
		}
		appendToChatArea("파일 전송 오류: " + reason);
	}

	@Override public void saved(String id, Path destination) {
		appendToChatArea("다운로드 완료: " + destination);
	}

	// 채팅 종료 버튼 클릭 처리 (전체 종료)
	private void handleClientExitButtonClick() {
		disconnectClient(false);
	}

	private void disconnectClient(boolean serverStopped) {
		socketEstablished = false;
		uploadId = null;
		chatGUI.attachments().removeAllElements();
		outgoing.close();
		CompletableFuture<Void> cleanup = files.clear();
		// 소켓을 먼저 닫아 막힌 송신을 깨운다. 서버의 연결 종료 처리에서 방도 정리한다.
		Thread.ofPlatform().name("chat-close").start(() -> {
			closeSocket();
			cleanup.join();
		});
		if (serverStopped) {
			JOptionPane.showMessageDialog(chatGUI, "서버가 종료되었습니다.", "서버 종료", JOptionPane.WARNING_MESSAGE);
		}
		chatGUI.dispose();
		loginGUI.dispose();
	}

	// 소켓 및 스트림 안전하게 닫기
	private void closeSocket() {
		try {
			if (socket != null) {
				socket.close(); // 입출력 스트림도 함께 닫힌다.
			}
		} catch (IOException e) {
			e.printStackTrace(); // 닫는 중 발생한 예외 로그 출력
		}
	}

	// 채팅방 탈퇴 버튼 클릭 처리
	private void handleExitRoomButtonClick() {
		System.out.println("채팅방 탈퇴 버튼 클릭됨");

		outgoing.leaveRoom();
		files.clear();
		if (!sendMsg("ExitRoom/" + myRoomID)) return;
		myRoomID = ""; // 현재 방 정보 초기화
		uploadId = null;
		chatGUI.attachments().removeAllElements();
		updateAttachmentControls();

		chatGUI.setRoom(myRoomID, !roomClientVC.isEmpty());
	}

	public static void main(String[] args) {
		SwingUtilities.invokeLater(Client2025::new);
	}
}
