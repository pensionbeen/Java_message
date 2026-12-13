package GUI;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.nio.file.Path;
import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JTextPane;
import javax.swing.ListSelectionModel;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;
import javax.swing.text.StyledDocument;

public class ClientChatFrame extends JFrame {
	private static final long serialVersionUID = 1L;
	private final JList<String> roomList;
	private final JList<String> clientList;
	private final JButton createRoomButton;
	private final JButton joinRoomButton;
	private final JButton noteButton;
	private final JButton disconnectButton;
	private final JButton leaveRoomButton;
	private final JLabel roomTitle;
	private final JTextPane transcript;
	private final SimpleAttributeSet transcriptText = new SimpleAttributeSet();
	private final JPanel attachmentBar;
	private final JLabel attachmentLabel;
	private final DefaultComboBoxModel<Path> attachments = new DefaultComboBoxModel<>();
	private final JComboBox<Path> attachmentList;
	private final JButton removeAttachmentButton;
	private final JButton attachButton;
	private final JTextField messageField;
	private final JButton sendButton;

	// 채팅방과 접속자 목록, 대화 영역, 메시지 및 첨부 입력부를 배치한다.
	public ClientChatFrame() {
		setTitle("Java Message");
		setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
		setMinimumSize(new Dimension(710, 470));

		PaperPanel contentPane = new PaperPanel(new BorderLayout(0, 10), PaperPanel.Surface.PAPER);
		contentPane.setBorder(PaperTheme.INSET);
		setContentPane(contentPane);

		JPanel body = new JPanel(new BorderLayout(10, 0));
		body.setOpaque(false);
		contentPane.add(body, BorderLayout.CENTER);

		JPanel sidebar = new JPanel(new BorderLayout(0, 10));
		sidebar.setPreferredSize(new Dimension(215, 0));
		sidebar.setOpaque(false);
		sidebar.setBorder(PaperTheme.INSET);
		body.add(sidebar, BorderLayout.WEST);

		JPanel directories = new JPanel(new GridLayout(2, 1, 0, 12));
		directories.setOpaque(false);
		sidebar.add(directories, BorderLayout.CENTER);

		JPanel rooms = new JPanel(new BorderLayout(0, 6));
		rooms.setOpaque(false);
		directories.add(rooms);

		JLabel roomsLabel = new JLabel("채팅방");
		roomsLabel.setForeground(PaperTheme.TEXT);
		roomsLabel.setFont(PaperTheme.HEADING);
		rooms.add(roomsLabel, BorderLayout.NORTH);

		roomList = new JList<>();
		roomList.setFont(PaperTheme.BODY);
		roomList.setBackground(PaperTheme.PANEL);
		roomList.setForeground(PaperTheme.TEXT);
		roomList.setSelectionBackground(PaperTheme.SELECTION);
		roomList.setSelectionForeground(PaperTheme.TEXT);
		roomList.setOpaque(false);
		roomList.setCellRenderer(new PaperListRenderer());
		roomList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		roomList.setFixedCellHeight(30);
		roomsLabel.setLabelFor(roomList);
		PaperPanel roomPaper = new PaperPanel(new BorderLayout(), PaperPanel.Surface.LIST);
		roomPaper.setBorder(PaperTheme.INSET);
		rooms.add(roomPaper, BorderLayout.CENTER);
		JScrollPane roomScroll = new JScrollPane(roomList);
		roomScroll.setBorder(null);
		roomScroll.setOpaque(false);
		roomScroll.getViewport().setOpaque(false);
		roomPaper.add(roomScroll, BorderLayout.CENTER);

		JPanel clients = new JPanel(new BorderLayout(0, 6));
		clients.setOpaque(false);
		directories.add(clients);

		JLabel clientsLabel = new JLabel("접속자");
		clientsLabel.setForeground(PaperTheme.TEXT);
		clientsLabel.setFont(PaperTheme.HEADING);
		clients.add(clientsLabel, BorderLayout.NORTH);

		clientList = new JList<>();
		clientList.setFont(PaperTheme.BODY);
		clientList.setBackground(PaperTheme.PANEL);
		clientList.setForeground(PaperTheme.TEXT);
		clientList.setSelectionBackground(PaperTheme.SELECTION);
		clientList.setSelectionForeground(PaperTheme.TEXT);
		clientList.setOpaque(false);
		clientList.setCellRenderer(new PaperListRenderer());
		clientList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		clientList.setFixedCellHeight(30);
		clientsLabel.setLabelFor(clientList);
		PaperPanel clientPaper = new PaperPanel(new BorderLayout(), PaperPanel.Surface.LIST);
		clientPaper.setBorder(PaperTheme.INSET);
		clients.add(clientPaper, BorderLayout.CENTER);
		JScrollPane clientScroll = new JScrollPane(clientList);
		clientScroll.setBorder(null);
		clientScroll.setOpaque(false);
		clientScroll.getViewport().setOpaque(false);
		clientPaper.add(clientScroll, BorderLayout.CENTER);

		JPanel sidebarActions = new JPanel(new GridLayout(2, 2, 6, 6));
		sidebarActions.setOpaque(false);
		sidebar.add(sidebarActions, BorderLayout.SOUTH);

		createRoomButton = new PaperButton("방 만들기");
		sidebarActions.add(createRoomButton);

		joinRoomButton = new PaperButton("참여");
		joinRoomButton.setEnabled(false);
		sidebarActions.add(joinRoomButton);

		noteButton = new PaperButton("쪽지");
		sidebarActions.add(noteButton);

		disconnectButton = new PaperButton("채팅 종료");
		sidebarActions.add(disconnectButton);

		JPanel conversation = new JPanel(new BorderLayout(0, 8));
		conversation.setOpaque(false);
		conversation.setBorder(PaperTheme.INSET);
		body.add(conversation, BorderLayout.CENTER);

		PaperPanel conversationHeader = new PaperPanel(new BorderLayout(8, 0), PaperPanel.Surface.LINEN);
		conversationHeader.setBorder(BorderFactory.createEmptyBorder(6, 14, 15, 14));
		conversationHeader.setPreferredSize(new Dimension(0, 58));
		contentPane.add(conversationHeader, BorderLayout.NORTH);

		roomTitle = new JLabel("채팅방을 선택하세요");
		roomTitle.setFont(PaperTheme.HEADING);
		roomTitle.setForeground(PaperTheme.TEXT);
		conversationHeader.add(roomTitle, BorderLayout.CENTER);

		leaveRoomButton = new PaperButton("나가기");
		leaveRoomButton.setEnabled(false);
		conversationHeader.add(leaveRoomButton, BorderLayout.EAST);

		transcript = new PaperTranscript();
		transcript.setBackground(PaperTheme.PANEL);
		transcript.setEditable(false);
		transcript.setFont(PaperTheme.BODY);
		transcript.setForeground(PaperTheme.TEXT);
		StyleConstants.setForeground(transcriptText, PaperTheme.TEXT);
		StyleConstants.setFontFamily(transcriptText, PaperTheme.BODY.getFamily());
		StyleConstants.setFontSize(transcriptText, 14);
		transcript.setCaretColor(PaperTheme.TEXT);
		transcript.setBorder(PaperTheme.INSET);
		transcript.getAccessibleContext().setAccessibleName("대화 내역");
		JScrollPane transcriptScroll = new JScrollPane(transcript);
		transcriptScroll.getViewport().setBackground(PaperTheme.PANEL);
		transcriptScroll.setBorder(PaperTheme.PANEL_BORDER);
		conversation.add(transcriptScroll, BorderLayout.CENTER);

		JPanel composer = new JPanel(new BorderLayout(0, 6));
		composer.setOpaque(false);
		conversation.add(composer, BorderLayout.SOUTH);

		attachmentBar = new JPanel(new BorderLayout(8, 0));
		attachmentBar.setOpaque(false);
		attachmentBar.setVisible(false);
		composer.add(attachmentBar, BorderLayout.NORTH);

		attachmentLabel = new JLabel("첨부");
		attachmentLabel.setFont(PaperTheme.BODY);
		attachmentLabel.setForeground(PaperTheme.TEXT);
		attachmentBar.add(attachmentLabel, BorderLayout.WEST);

		attachmentList = new JComboBox<>(attachments);
		attachmentList.setFont(PaperTheme.BODY);
		attachmentList.setBackground(PaperTheme.PANEL);
		attachmentList.setForeground(PaperTheme.TEXT);
		attachmentLabel.setLabelFor(attachmentList);
		attachmentBar.add(attachmentList, BorderLayout.CENTER);

		removeAttachmentButton = new PaperButton("×");
		removeAttachmentButton.setToolTipText("선택한 파일 첨부 취소");
		removeAttachmentButton.getAccessibleContext().setAccessibleName("선택한 첨부 제거");
		attachmentBar.add(removeAttachmentButton, BorderLayout.EAST);

		JPanel messageRow = new JPanel(new BorderLayout(8, 0));
		messageRow.setOpaque(false);
		composer.add(messageRow, BorderLayout.SOUTH);

		attachButton = new PaperButton("첨부");
		attachButton.setEnabled(false);
		messageRow.add(attachButton, BorderLayout.WEST);

		messageField = new PaperField(20);
		messageField.setFont(PaperTheme.ROOMTEXT);
		messageField.setEditable(false);
		messageField.setToolTipText("메시지 입력");
		messageField.getAccessibleContext().setAccessibleName("메시지 입력");
		messageRow.add(messageField, BorderLayout.CENTER);

		sendButton = new PaperButton("전송");
		sendButton.setEnabled(false);
		PaperTheme.useSendSeal(sendButton);
		messageRow.add(sendButton, BorderLayout.EAST);

		setSize(940, 620);
		setLocationByPlatform(true);
		configureAttachments();
	}

	// 첨부 목록에 파일 이름을 표시하고 전체 경로를 도움말로 설정한다.
	private void configureAttachments() {
		DefaultListCellRenderer renderer = new DefaultListCellRenderer();
		attachmentList.setRenderer((list, file, index, selected, focus) -> {
			JLabel label = (JLabel) renderer.getListCellRendererComponent(
					list, file == null ? "" : file.getFileName(), index, selected, focus);
			label.setBackground(selected ? PaperTheme.SELECTION : PaperTheme.PANEL);
			label.setForeground(PaperTheme.TEXT);
			label.setToolTipText(file == null ? null : file.toString());
			return label;
		});
	}

	// 첨부 개수와 전송 상태에 따라 첨부 표시줄과 버튼 상태를 갱신한다.
	public void showAttachments(boolean inRoom, boolean uploading) {
		int count = attachments.getSize();
		attachButton.setEnabled(inRoom && !uploading);
		attachmentList.setEnabled(!uploading);
		removeAttachmentButton.setEnabled(!uploading);
		attachmentLabel.setText((uploading ? "전송 중 " : "첨부 ") + count + "개");
		attachmentBar.setVisible(count > 0);
	}

	// 채팅방 이름을 표시하고 입장 여부에 따라 입력란과 버튼 상태를 갱신한다.
	public void setRoom(String room, boolean roomsAvailable) {
		boolean inRoom = !room.isEmpty();
		roomTitle.setText(inRoom ? room : "채팅방을 선택하세요");
		joinRoomButton.setEnabled(!inRoom && roomsAvailable);
		createRoomButton.setEnabled(!inRoom);
		leaveRoomButton.setEnabled(inRoom);
		messageField.setEditable(inRoom);
		sendButton.setEnabled(inRoom);
	}

	// 보낸 사람과 메시지를 추가하고 내 메시지는 오른쪽, 상대 메시지는 왼쪽에 정렬한다.
	public void appendMessage(String sender, String message, boolean ownMessage) {
		StyledDocument document = transcript.getStyledDocument();
		SimpleAttributeSet layout = new SimpleAttributeSet();
		StyleConstants.setAlignment(layout, ownMessage ? StyleConstants.ALIGN_RIGHT : StyleConstants.ALIGN_LEFT);
		StyleConstants.setSpaceAbove(layout, 4);
		StyleConstants.setSpaceBelow(layout, 4);

		SimpleAttributeSet body = new SimpleAttributeSet();
		StyleConstants.setBackground(body, ownMessage ? PaperTheme.OWN_MESSAGE : PaperTheme.OTHER_MESSAGE);
		StyleConstants.setFontFamily(body, PaperTheme.ROOMTEXT.getFamily());
		StyleConstants.setFontSize(body, 15);
		StyleConstants.setForeground(body, PaperTheme.TEXT);
		try {
			int start = document.getLength();
			document.insertString(start, sender + "\n", transcriptText);
			document.insertString(document.getLength(), "\u00a0" + message + "\u00a0\n", body);
			document.setParagraphAttributes(start, document.getLength() - start, layout, true);
			document.setParagraphAttributes(document.getLength(), 0, new SimpleAttributeSet(), true);
			transcript.setCaretPosition(document.getLength());
		} catch (BadLocationException e) {
			throw new IllegalStateException(e);
		}
	}

	// 지정한 스타일을 적용해 대화 내역 끝에 텍스트를 추가한다.
	public void appendTranscript(String text, AttributeSet style) {
		StyledDocument document = transcript.getStyledDocument();
		try {
			document.insertString(document.getLength(), text, style == null ? transcriptText : style);
			transcript.setCaretPosition(document.getLength());
		} catch (BadLocationException e) {
			throw new IllegalStateException(e);
		}
	}

	// 첨부 파일 링크에 사용하는 색상을 반환한다.
	public Color attachmentLinkColor() { return PaperTheme.LINK; }
	// 채팅방 목록을 반환한다.
	public JList<String> roomList() { return roomList; }
	// 접속자 목록을 반환한다.
	public JList<String> clientList() { return clientList; }
	// 채팅방 생성 버튼을 반환한다.
	public JButton createRoomButton() { return createRoomButton; }
	// 채팅방 참여 버튼을 반환한다.
	public JButton joinRoomButton() { return joinRoomButton; }
	// 쪽지 버튼을 반환한다.
	public JButton noteButton() { return noteButton; }
	// 채팅 종료 버튼을 반환한다.
	public JButton disconnectButton() { return disconnectButton; }
	// 채팅방 나가기 버튼을 반환한다.
	public JButton leaveRoomButton() { return leaveRoomButton; }
	// 대화 내역을 표시하는 텍스트 영역을 반환한다.
	public JTextPane transcript() { return transcript; }
	// 첨부 파일 경로를 담는 목록 모델을 반환한다.
	public DefaultComboBoxModel<Path> attachments() { return attachments; }
	// 첨부 파일을 선택하는 콤보 상자를 반환한다.
	public JComboBox<Path> attachmentList() { return attachmentList; }
	// 선택한 첨부 파일을 제거하는 버튼을 반환한다.
	public JButton removeAttachmentButton() { return removeAttachmentButton; }
	// 파일 첨부 버튼을 반환한다.
	public JButton attachButton() { return attachButton; }
	// 메시지 입력란을 반환한다.
	public JTextField messageField() { return messageField; }
	// 메시지 전송 버튼을 반환한다.
	public JButton sendButton() { return sendButton; }
}
