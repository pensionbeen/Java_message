package GUI;

import java.awt.Graphics;
import javax.swing.JTextField;

public class PaperField extends JTextField {
	private static final long serialVersionUID = 1L;

	// 초기 내용과 열 수 지정이 없는 입력란을 만든다.
	public PaperField() {
		this("", 0);
	}

	// 지정한 열 수를 사용하는 빈 입력란을 만든다.
	public PaperField(int columns) {
		this("", columns);
	}

	// 초기 내용과 열 수를 설정하고 글꼴, 색상, 여백을 적용한다.
	public PaperField(String text, int columns) {
		super(text, columns);
		setOpaque(false);
		setFont(PaperTheme.BODY);
		setBackground(PaperTheme.PANEL);
		setForeground(PaperTheme.TEXT);
		setCaretColor(PaperTheme.TEXT);
		setSelectionColor(PaperTheme.SELECTION);
		setSelectedTextColor(PaperTheme.TEXT);
		setBorder(PaperTheme.FIELD_BORDER);
	}

	// 스티치 이미지나 대체 배경을 그리고 포커스가 있으면 테두리를 표시한다.
	@Override
	protected void paintComponent(Graphics graphics) {
		if (PaperTheme.FIELD == null) {
			graphics.setColor(PaperTheme.PANEL);
			graphics.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
		} else {
			PaperTheme.drawArtwork(graphics, PaperTheme.FIELD, getWidth(), getHeight());
		}
		if (hasFocus()) {
			graphics.setColor(PaperTheme.LINK);
			graphics.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 12, 12);
		}
		super.paintComponent(graphics);
	}
}
