package GUI;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

public class ServerFrame extends JFrame {
	private static final long serialVersionUID = 1L;
	private final JTextField portField;
	private final JButton startButton;
	private final JButton stopButton;
	private final JTextArea logArea;

	// 포트 입력란, 서버 제어 버튼, 상태 표시와 로그 영역을 배치한다.
	public ServerFrame() {
		setTitle("서버 관리");
		setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
		setMinimumSize(new Dimension(480, 340));

		PaperPanel contentPane = new PaperPanel(new BorderLayout(0, 12), PaperPanel.Surface.PAPER);
		contentPane.setBorder(PaperTheme.INSET);
		setContentPane(contentPane);

		JPanel top = new JPanel(new BorderLayout(0, 8));
		top.setOpaque(false);
		contentPane.add(top, BorderLayout.NORTH);

		PaperPanel banner = new PaperPanel(new BorderLayout(), PaperPanel.Surface.LINEN);
		banner.setPreferredSize(new Dimension(0, 50));
		top.add(banner, BorderLayout.NORTH);

		JPanel header = new JPanel(new BorderLayout(0, 8));
		header.setOpaque(false);
		header.setBorder(PaperTheme.INSET);
		top.add(header, BorderLayout.CENTER);

		JPanel controls = new JPanel(new FlowLayout(FlowLayout.LEADING, 8, 0));
		controls.setOpaque(false);
		header.add(controls, BorderLayout.NORTH);

		JLabel portLabel = new JLabel("포트");
		portLabel.setFont(PaperTheme.HEADING);
		portLabel.setForeground(PaperTheme.TEXT);
		controls.add(portLabel);

		portField = new PaperField("12345", 8);
		portLabel.setLabelFor(portField);
		controls.add(portField);

		startButton = new PaperButton("▶  서버 실행");
		controls.add(startButton);

		stopButton = new PaperButton("■  서버 중지");
		stopButton.setEnabled(false);
		controls.add(stopButton);

		JPanel logPanel = new JPanel(new BorderLayout(0, 8));
		logPanel.setOpaque(false);
		logPanel.setBorder(PaperTheme.INSET);
		contentPane.add(logPanel, BorderLayout.CENTER);

		JLabel logLabel = new JLabel("서버 로그");
		logLabel.setFont(PaperTheme.HEADING);
		logLabel.setForeground(PaperTheme.TEXT);
		logPanel.add(logLabel, BorderLayout.NORTH);

		logArea = new JTextArea();
		logArea.setLineWrap(true);
		logArea.setEditable(false);
		logArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
		logArea.setBackground(PaperTheme.PANEL);
		logArea.setOpaque(false);
		logArea.setForeground(PaperTheme.TEXT);
		logArea.setBorder(PaperTheme.INSET);
		logLabel.setLabelFor(logArea);

		JScrollPane logScroll = new JScrollPane(logArea);
		logScroll.setBorder(PaperTheme.PANEL_BORDER);
		logScroll.setOpaque(false);
		logScroll.getViewport().setOpaque(false);
		logPanel.add(logScroll, BorderLayout.CENTER);

		getRootPane().setDefaultButton(startButton);
		setSize(560, 405);
		setLocationByPlatform(true);
	}

	// 포트 입력란의 값에서 앞뒤 공백을 제거해 반환한다.
	public String portText() { return portField.getText().trim(); }
	// 서버 실행 버튼을 반환한다.
	public JButton startButton() { return startButton; }
	// 서버 중지 버튼을 반환한다.
	public JButton stopButton() { return stopButton; }

	// 상태 표시 색상을 바꾸고 중지 버튼만 활성화하며 포트 입력을 잠근다.
	public void setRunning(int port) {
		startButton.setEnabled(false);
		stopButton.setEnabled(true);
		portField.setEditable(false);
	}

	// 서버 중지가 진행되는 동안 중지 버튼을 비활성화한다.
	public void setStopping() {
		stopButton.setEnabled(false);
	}

	// 상태 표시 색상을 되돌리고 실행 버튼과 포트 입력을 다시 사용할 수 있게 한다.
	public void setStopped() {
		startButton.setEnabled(true);
		portField.setEditable(true);
	}

	// 스윙 이벤트 스레드에서 로그를 추가하고 커서를 마지막으로 옮긴다.
	public void appendLog(String message) {
		if (!SwingUtilities.isEventDispatchThread()) {
			SwingUtilities.invokeLater(() -> appendLog(message));
			return;
		}
		logArea.append(message);
		logArea.setCaretPosition(logArea.getDocument().getLength());
	}
}
