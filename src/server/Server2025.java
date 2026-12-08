package server;

import common.FileProtocol;
import java.awt.*;
import java.awt.event.*;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.Vector;
import java.util.concurrent.TimeUnit;

import javax.swing.*;
import javax.swing.border.EmptyBorder;

public class Server2025 extends JFrame implements ActionListener {
	private static final long serialVersionUID = 1L;
	private JPanel contentPane;
	private JTextField port_tf; // 포트 번호 입력 필드
	private JTextArea textArea = new JTextArea(); // 서버 로그 출력
	private JButton startBtn = new JButton("서버 실행"); // 서버 시작 버튼
	private JButton stopBtn = new JButton("서버 중지"); // 서버 중지 버튼

	// 소켓 생성 및 연결 부분
	private ServerSocket serverSocket; // 서버 소켓
	private final Vector<ClientInfo> connections = new Vector<>(); // 로그인 대기 중인 연결도 종료한다.
	private int port = 12345; // 기본 포트 번호

	// 기타 변수 관리
	private Vector<ClientInfo> clientVC = new Vector<ClientInfo>(); // 클라이언트 정보 저장 벡터
	private Vector<RoomInfo> roomVC = new Vector<RoomInfo>(); // 방 정보 저장 벡터

	public Server2025() {
		initGUI(); // GUI 초기화 메서드 호출
		setupActionListeners(); // 버튼 리스너 설정
	}

	public void initGUI() {
		setTitle("Server Application"); // 프레임 제목 설정
		setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		addWindowListener(new WindowAdapter() {
			@Override public void windowClosing(WindowEvent e) {
				if (serverSocket != null && !serverSocket.isClosed()) stopServer();
			}
		});
		setBounds(30, 100, 321, 370); // 프레임 위치 및 크기 설정

		contentPane = new JPanel();
		contentPane.setBorder(new EmptyBorder(5, 5, 5, 5)); // 패널 테두리 설정
		setContentPane(contentPane);
		contentPane.setLayout(new BorderLayout()); // 레이아웃 변경

		JPanel topPanel = new JPanel();
		contentPane.add(topPanel, BorderLayout.NORTH); // 상단 패널 추가

		JLabel portNumberLabel = new JLabel("포트 번호");
		topPanel.add(portNumberLabel); // 포트 번호 레이블 추가

		port_tf = new JTextField();
		port_tf.setColumns(20);
		topPanel.add(port_tf); // 포트 번호 입력 필드 추가

		JPanel bottomPanel = new JPanel();
		contentPane.add(bottomPanel, BorderLayout.SOUTH); // 하단 패널 추가

		startBtn.setBounds(12, 286, 138, 23);
		bottomPanel.add(startBtn); // 서버 시작 버튼 추가

		stopBtn.setBounds(155, 286, 138, 23);
		bottomPanel.add(stopBtn);
		stopBtn.setEnabled(false); // 처음 실행 시에는 중지 버튼 비활성화.

		JScrollPane scrollPane = new JScrollPane();
		contentPane.add(scrollPane, BorderLayout.CENTER);

		textArea.setEditable(false);
		scrollPane.setViewportView(textArea); // 로그 출력 영역 설정

		this.setVisible(true); // 화면 보이기
	}

	void setupActionListeners() {
		startBtn.addActionListener(this);
		stopBtn.addActionListener(this);
	}

	@Override
	public void actionPerformed(ActionEvent e) {
		if (e.getSource() == startBtn) {
			startServer();
		} else if (e.getSource() == stopBtn) {
			stopServer();
		}
	}

	private void startServer() {
		try {
			port = Integer.parseInt(port_tf.getText().trim());
			serverSocket = new ServerSocket(port);
			textArea.append("서버가 포트 " + port + "에서 시작되었습니다.\n");

			startBtn.setEnabled(false); // 서버 시작 후에는 시작 버튼 비활성화
			port_tf.setEditable(false); // 서버 실행 중에는 포트 번호 수정 불가
			stopBtn.setEnabled(true); // 서버 실행 후에는 중지 버튼 활성화

			// 클라이언트 접속을 기다리는 스레드 시작
			waitForClientConnection();
		} catch (NumberFormatException e) {
			textArea.append("잘못된 포트 번호입니다.\n");
		} catch (IOException e) {
			textArea.append("서버 시작 오류: " + e.getMessage() + "\n");
		}
	}

	private void stopServer() {
		stopBtn.setEnabled(false);
		ClientInfo[] clients;
		synchronized (connections) {
			try {
				serverSocket.close();
			} catch (IOException e) {
				textArea.append("서버 종료 오류: " + e.getMessage() + "\n");
			}
			clients = connections.toArray(new ClientInfo[0]);
		}
		new Thread(() -> {
			// 종료 알림은 가능하면 전달하되, 응답하지 않는 연결 때문에 종료가 멈추지 않게 한다.
			for (ClientInfo c : clients) {
				if (clientVC.contains(c)) c.sendMsg("ServerShutdown/Bye");
				else c.closeStreams();
			}
			try {
				try {
					long deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(250);
					for (ClientInfo c : clients)
						TimeUnit.NANOSECONDS.timedJoin(c, deadline - System.nanoTime());
				} finally {
					for (ClientInfo c : clients) c.closeStreams();
				}
				// 각 연결의 finally가 방과 임시 파일을 정리한 뒤에 재시작을 허용한다.
				for (ClientInfo c : clients) c.join();
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			SwingUtilities.invokeLater(() -> {
				startBtn.setEnabled(true);
				port_tf.setEditable(true);
			});
		}, "server-stop").start();
	}

	private void waitForClientConnection() {
		ServerSocket listener = serverSocket;
		new Thread(() -> {
			try {
				while (!listener.isClosed()) {
					Socket socket = listener.accept();
					synchronized (connections) {
						if (listener.isClosed()) {
							socket.close();
							break;
						}
						ClientInfo client = new ClientInfo(socket);
						connections.add(client);
						client.start();
					}
				}
			} catch (IOException e) {
				if (!listener.isClosed()) textArea.append("클라이언트 연결 오류: " + e.getMessage() + "\n");
			}
		}, "server-accept").start();
	}

	class ClientInfo extends Thread {
		private final Socket clientSocket;
		private final ClientOutbox outbox = new ClientOutbox();
		private DataInputStream dis;
		private DataOutputStream dos;
		private String clientID = "";
		private RoomInfo room; // 방 이름이 같아도 다시 만든 방은 별개의 객체다.
		private Upload upload; // 이 연결의 수신 스레드만 수정한다.

		public ClientInfo(Socket socket) {
			clientSocket = socket;
		}

		@Override
		public void run() {
			try {
				dis = new DataInputStream(clientSocket.getInputStream());
				dos = new DataOutputStream(clientSocket.getOutputStream());
				if (!initNewClient()) return;
				Thread.ofVirtual().name("client-output").start(this::sendOutput);
				while (!clientSocket.isClosed()) parseMsg(dis.readUTF());
			} catch (IOException e) {
				// 네트워크 끊김도 정상 퇴장과 같은 경로로 정리한다.
			} finally {
				closeStreams();
				try {
					handleClientExitProtocol();
				} finally {
					connections.remove(this);
				}
			}
		}

		private boolean initNewClient() throws IOException {
			clientID = dis.readUTF();
			ClientInfo[] existing;
			// 등록 직후 다른 스레드가 보내는 알림이 로그인 응답보다 앞서지 않도록 한다.
			synchronized (outbox) {
				synchronized (clientVC) {
					for (ClientInfo c : clientVC) {
						if (c.clientID.equals(clientID)) {
							// 미등록 연결이므로 아직 출력 스레드가 없다.
							dos.writeUTF("DuplicateClientID");
							return false;
						}
					}
					existing = clientVC.toArray(new ClientInfo[0]);
					clientVC.add(this);
				}
				sendMsg("GoodClientID");
				for (ClientInfo c : existing) sendMsg("OldClient/" + c.clientID);
				for (RoomInfo r : roomVC.toArray(new RoomInfo[0])) sendMsg("OldRoom/" + r.roomID);
				sendMsg("RoomJlistUpdate/Update");
			}
			textArea.append("new Client: " + clientID + "\n");
			for (ClientInfo c : existing) c.sendMsg("NewClient/" + clientID);
			broadCast("ClientJlistUpdate/Update");
			return true;
		}

		// 로그인 후에는 이 스레드만 소켓에 쓴다. 다운로드 중에도 수신 스레드는 채팅과 퇴장 요청을 처리한다.
		private void sendOutput() {
			byte[] buffer = new byte[FileProtocol.CHUNK_BYTES];
			try {
				String message;
				while ((message = outbox.nextFrame(buffer)) != null) {
					dos.writeUTF(message);
					if (message.equals("ServerShutdown/Bye")) break;
				}
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			} catch (IOException e) {
				// 연결이 끊기면 수신 스레드도 깨워 방과 파일을 정리한다.
			} finally {
				closeStreams();
			}
		}

		void sendMsg(String msg) {
			if (!outbox.offer(msg)) closeStreams();
		}

		public void parseMsg(String str) {
			if (str.startsWith("File")) {
				handleFileFrame(str);
				return;
			}
			textArea.append(clientID + " 사용자로부터 수신한 메시지: " + str + "\n");
			String[] fields = str.split("/", 3);
			String target = fields.length > 1 ? fields[1] : "";
			switch (fields[0]) {
			case "Note":
				if (fields.length == 3) handleNoteProtocol(target, fields[2]);
				break;
			case "CreateRoom":
				handleCreateRoomProtocol(target);
				break;
			case "JoinRoom":
				handleJoinRoomProtocol(target);
				break;
			case "SendMsg":
				if (fields.length == 3) handleSendMsgProtocol(target, fields[2]);
				break;
			case "ClientExit":
				closeStreams();
				break;
			case "ExitRoom":
				if (room != null && room.roomID.equals(target)) handleExitRoomProtocol();
				break;
			default:
				break;
			}
		}

		private void handleNoteProtocol(String receiverID, String note) {
			for (ClientInfo c : clientVC.toArray(new ClientInfo[0])) {
				if (c.clientID.equals(receiverID)) {
					c.sendMsg("Note/" + clientID + "/" + note);
					break;
				}
			}
		}

		private void handleCreateRoomProtocol(String roomID) {
			if (room != null || roomID.isBlank()) return;
			synchronized (outbox) {
				synchronized (roomVC) {
					if (findRoom(roomID) == null) {
						room = new RoomInfo(roomID);
						room.RoomClientVC.add(this);
						roomVC.add(room);
					}
				}
				if (room == null) {
					sendMsg("CreateRoomFail/OK");
					return;
				}
				sendMsg("CreateRoom/" + roomID);
			}
			broadCast("NewRoom/" + roomID);
			broadCast("RoomJlistUpdate/Update");
		}

		private void handleJoinRoomProtocol(String roomID) {
			if (room != null) return;
			ClientInfo[] previous;
			StoredFile[] history;
			synchronized (outbox) {
				synchronized (roomVC) {
					room = findRoom(roomID);
					if (room == null) return;
					previous = room.RoomClientVC.toArray(new ClientInfo[0]);
					history = room.files.values().toArray(new StoredFile[0]);
					room.RoomClientVC.add(this);
				}
				// 방 입장 응답과 기존 파일 목록이 이후 게시 알림보다 먼저 도착하게 한다.
				sendMsg("JoinRoom/" + roomID);
				for (StoredFile file : history) sendMsg(file.notice());
			}
			for (ClientInfo c : previous)
				c.sendMsg("JoinRoomMsg/가입/***" + clientID + "님이 입장하셨습니다.********");
		}

		private void handleSendMsgProtocol(String roomID, String body) {
			if (room != null && room.roomID.equals(roomID))
				room.broadcastRoomMsg("SendMsg/" + clientID + "/" + body);
		}

		private void handleClientExitProtocol() {
			handleExitRoomProtocol();
			if (clientVC.remove(this)) {
				broadCast("ClientExit/" + clientID);
				broadCast("ClientJlistUpdate/Update");
			}
		}

		private void handleExitRoomProtocol() {
			discardUpload();
			RoomInfo oldRoom = room;
			if (oldRoom == null) return;
			outbox.leaveRoom(); // 마지막 멤버라면 파일을 삭제하기 전에 열린 읽기 핸들을 닫는다.
			boolean lastMember;
			synchronized (roomVC) {
				room = null;
				oldRoom.RoomClientVC.remove(this);
				lastMember = oldRoom.RoomClientVC.isEmpty();
				if (lastMember) roomVC.remove(oldRoom);
			}
			if (lastMember) {
				for (StoredFile file : oldRoom.files.values()) deleteTemp(file.path());
				broadCast("RoomOut/" + oldRoom.roomID);
				broadCast("RoomJlistUpdate/Update");
			} else {
				oldRoom.broadcastRoomMsg("ExitRoomMsg/탈퇴/***" + clientID + "님이 채팅방에서 나갔습니다.********");
			}
		}

		private void handleFileFrame(String frame) {
			String[] fields = frame.split("/", 5);
			if (fields.length < 2 || !FileProtocol.validId(fields[1])) return;
			String id = fields[1];
			try {
				switch (fields[0]) {
				case "FileStart":
					if (fields.length != 4 || room == null || upload != null)
						throw new IllegalArgumentException("파일을 올릴 수 없는 상태입니다.");
					String name = FileProtocol.decodeText(fields[2]);
					long size = Long.parseLong(fields[3]);
					if (!FileProtocol.validName(name) || size < 0 || size > FileProtocol.MAX_BYTES)
						throw new IllegalArgumentException("파일 이름 또는 크기를 확인해 주세요.");
					upload = new Upload(id, name, size);
					break;
				case "FileChunk":
					if (!isUploading(id)) return;
					if (fields.length != 3) throw new IllegalArgumentException();
					upload.append(FileProtocol.decodeChunk(fields[2]));
					break;
				case "FileEnd":
					if (!isUploading(id)) return;
					if (fields.length != 2) throw new IllegalArgumentException();
					finishUpload();
					break;
				case "FileAbort":
					if (isUploading(id)) discardUpload();
					break;
				case "FileGet":
					if (fields.length != 2) throw new IllegalArgumentException();
					downloadFile(id);
					break;
				default:
					break;
				}
			} catch (IOException | IllegalArgumentException e) {
				if (!fields[0].equals("FileGet") && isUploading(id)) discardUpload();
				SwingUtilities.invokeLater(() -> textArea.append(clientID + ": 파일 전송 실패 (" + id + ")\n"));
				sendMsg("FileError/" + id + "/파일을 전송할 수 없습니다. 파일 크기와 채팅방 상태를 확인하세요.");
			}
		}

		// 조각 수신, 완료, 취소는 요청 ID가 현재 업로드와 일치할 때만 처리한다.
		private boolean isUploading(String id) {
			return upload != null && upload.requestID.equals(id);
		}

		private void finishUpload() throws IOException {
			// 받은 바이트 수가 처음 알린 크기와 일치해야 채팅방에 파일을 게시한다.
			if (room == null || upload.written != upload.size) throw new IOException();
			upload.out.close();
			// 게시된 파일에는 새 ID를 붙인다. 원래 요청 ID는 보낸 사람에게 업로드 완료를 알릴 때 쓴다.
			StoredFile file = new StoredFile(UUID.randomUUID().toString(), room.roomID, clientID,
					upload.name, upload.size, upload.path);
			ClientInfo[] recipients;
			synchronized (roomVC) {
				room.files.put(file.id(), file);
				recipients = room.RoomClientVC.toArray(new ClientInfo[0]);
			}
			String request = upload.requestID;
			upload = null; // 여기서부터 방이 파일을 소유한다.
			SwingUtilities.invokeLater(() -> textArea.append(file.sender() + ": " + file.room() + " 방에 "
					+ file.name() + " (" + file.size() + "바이트) 게시\n"));
			String notice = file.notice();
			// 보낸 사람도 자기 첨부를 클릭할 수 있도록 혼자 있는 방에서도 게시 알림을 보낸다.
			sendMsg(notice);
			sendMsg("FileUploaded/" + request);
			for (ClientInfo c : recipients) {
				if (c != this) c.sendMsg(notice);
			}
		}

		private void downloadFile(String id) throws IOException {
			StoredFile file;
			synchronized (roomVC) {
				// 다운로드 요청은 요청자가 현재 참여한 방의 첨부 목록에서만 찾는다.
				file = room == null ? null : room.files.get(id);
			}
			if (file == null) throw new IOException();
			outbox.download(id, file.path());
		}

		private void discardUpload() {
			if (upload == null) return;
			try {
				upload.out.close();
			} catch (IOException e) {
				System.err.println("임시 파일 닫기 실패: " + e.getMessage());
			}
			deleteTemp(upload.path);
			upload = null;
		}

		private void broadCast(String message) {
			for (ClientInfo c : clientVC.toArray(new ClientInfo[0])) c.sendMsg(message);
		}

		private void closeStreams() {
			try {
				clientSocket.close(); // 연결된 양쪽 스트림도 닫힌다.
			} catch (IOException e) {
				System.err.println("소켓 닫기 실패: " + e.getMessage());
			} finally {
				outbox.close();
			}
		}
	}

	// 파일의 실제 서버 경로에는 클라이언트가 보낸 이름을 사용하지 않는다.
	private static class Upload {
		final String requestID, name;
		final long size;
		final Path path;
		final OutputStream out;
		long written;

		Upload(String requestID, String name, long size) throws IOException {
			this.requestID = requestID;
			this.name = name;
			this.size = size;
			path = Files.createTempFile("java-message-", ".upload");
			try {
				out = Files.newOutputStream(path);
			} catch (IOException e) {
				deleteTemp(path);
				throw e;
			}
		}

		void append(byte[] chunk) throws IOException {
			if (chunk.length == 0 || chunk.length > FileProtocol.CHUNK_BYTES || written + chunk.length > size)
				throw new IOException();
			out.write(chunk);
			written += chunk.length;
		}
	}

	private record StoredFile(String id, String room, String sender, String name, long size, Path path) {
		// 채팅에는 파일 ID, 보낸 사람, 이름, 크기 등을 알리고 파일 내용은 다운로드 요청이 오면 보낸다.
		String notice() {
			return "FilePosted/" + id + "/" + FileProtocol.encodeText(room) + "/"
					+ FileProtocol.encodeText(sender) + "/" + FileProtocol.encodeText(name) + "/" + size;
		}
	}

	private static void deleteTemp(Path path) {
		try {
			Files.deleteIfExists(path);
		} catch (IOException e) {
			System.err.println("임시 파일 삭제 실패: " + e.getMessage());
		}
	}

	private RoomInfo findRoom(String name) {
		// 호출자가 roomVC를 잠근 상태에서 조회한다.
		for (RoomInfo r : roomVC) if (r.roomID.equals(name)) return r;
		return null;
	}

	class RoomInfo {
		private final String roomID;
		private final Vector<ClientInfo> RoomClientVC = new Vector<>();
		// 늦게 입장한 사용자에게도 첨부를 게시 순서대로 보여 준다. 마지막 사람이 나가면 서버 파일도 정리한다.
		private final Map<String, StoredFile> files = new LinkedHashMap<>();

		RoomInfo(String roomID) {
			this.roomID = roomID;
		}

		void broadcastRoomMsg(String message) {
			for (ClientInfo c : RoomClientVC.toArray(new ClientInfo[0])) c.sendMsg(message);
		}
	}

	public static void main(String[] args) {
		new Server2025();
	}
}
