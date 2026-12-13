package GUI;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;

public class ClientLoginFrame extends JFrame {
	private static final long serialVersionUID = 1L;
	private final JTextField serverIp;
	private final JTextField serverPort;
	private final JTextField clientId;
	private final JButton loginButton;

	// 서버 IP, 포트, 아이디 입력란과 로그인 버튼을 배치한다.
	public ClientLoginFrame() {
		setTitle("Java Message");
		setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		setMinimumSize(new Dimension(410, 345));

		PaperPanel contentPane = new PaperPanel(new BorderLayout(0, 14), PaperPanel.Surface.PAPER);
		contentPane.setBorder(PaperTheme.INSET);
		setContentPane(contentPane);

		PaperPanel header = new PaperPanel(new BorderLayout(), PaperPanel.Surface.LINEN);
		header.setPreferredSize(new Dimension(0, 58));
		contentPane.add(header, BorderLayout.NORTH);

		JPanel form = new JPanel(new BorderLayout(12, 0));
		form.setOpaque(false);
		form.setBorder(PaperTheme.INSET);
		contentPane.add(form, BorderLayout.CENTER);

		JPanel labels = new JPanel(new GridLayout(3, 1, 0, 10));
		labels.setOpaque(false);
		form.add(labels, BorderLayout.WEST);

		JPanel fields = new JPanel(new GridLayout(3, 1, 0, 10));
		fields.setOpaque(false);
		form.add(fields, BorderLayout.CENTER);

		JLabel ipLabel = new JLabel("서버 IP");
		ipLabel.setFont(PaperTheme.HEADING);
		ipLabel.setForeground(PaperTheme.TEXT);
		labels.add(ipLabel);

		serverIp = new PaperField("127.0.0.1", 16);
		ipLabel.setLabelFor(serverIp);
		fields.add(serverIp);

		JLabel portLabel = new JLabel("포트");
		portLabel.setFont(PaperTheme.HEADING);
		portLabel.setForeground(PaperTheme.TEXT);
		labels.add(portLabel);

		serverPort = new PaperField("12345", 16);
		portLabel.setLabelFor(serverPort);
		fields.add(serverPort);

		JLabel idLabel = new JLabel("아이디");
		idLabel.setFont(PaperTheme.HEADING);
		idLabel.setForeground(PaperTheme.TEXT);
		labels.add(idLabel);

		clientId = new PaperField(16);
		idLabel.setLabelFor(clientId);
		fields.add(clientId);

		JPanel actions = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 6));
		actions.setOpaque(false);
		contentPane.add(actions, BorderLayout.SOUTH);

		loginButton = new PaperButton("로그인");
		loginButton.setFont(PaperTheme.HEADING);
		loginButton.setPreferredSize(new Dimension(132, 42));
		actions.add(loginButton);
		getRootPane().setDefaultButton(loginButton);

		setSize(465, 355);
		setLocationByPlatform(true);
	}

	// 서버 IP 입력란을 반환한다.
	public JTextField serverIp() { return serverIp; }
	// 서버 포트 입력란을 반환한다.
	public JTextField serverPort() { return serverPort; }
	// 아이디 입력란을 반환한다.
	public JTextField clientId() { return clientId; }
	// 로그인 버튼을 반환한다.
	public JButton loginButton() { return loginButton; }
}
