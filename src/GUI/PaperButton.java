package GUI;

import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.BorderFactory;
import javax.swing.JButton;

public class PaperButton extends JButton {
	private static final long serialVersionUID = 1L;
	private static final Color DISABLED = new Color(0xE4C5A8);

	// 표시할 문구가 없는 버튼을 만든다.
	public PaperButton() {
		this("");
	}

	// 지정한 문구를 표시하는 버튼을 만들고 종이 테마의 글꼴과 색상을 설정한다.
	public PaperButton(String text) {
		super(text);
		setFont(PaperTheme.BODY);
		setBackground(PaperTheme.CONTROL);
		setForeground(PaperTheme.PANEL);
		setBorder(BorderFactory.createEmptyBorder(7, 14, 7, 14));
		setContentAreaFilled(false);
		setOpaque(false);
		setRolloverEnabled(true);
	}

	// 버튼 상태에 맞춰 둥근 배경을 그리고 포커스가 있으면 테두리를 표시한다.
	@Override
	protected void paintComponent(Graphics graphics) {
		Graphics2D g = (Graphics2D) graphics.create();
		try {
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			if (getIcon() == null || getText() != null) {
				Color fill = isEnabled() ? getBackground() : DISABLED;
				if (getModel().isPressed()) fill = fill.darker();
				else if (getModel().isRollover()) fill = fill.brighter();
				g.setColor(fill);
				g.fillRoundRect(0, 0, getWidth(), getHeight(), 14, 14);
			}
			if (isFocusOwner()) {
				g.setColor(PaperTheme.TEXT);
				g.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 14, 14);
			}
		} finally {
			g.dispose();
		}
		super.paintComponent(graphics);
	}
}
