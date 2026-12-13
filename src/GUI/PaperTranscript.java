package GUI;

import java.awt.Graphics;
import java.awt.Graphics2D;
import javax.swing.JTextPane;

public class PaperTranscript extends JTextPane {
	private static final long serialVersionUID = 1L;

	// 기본 불투명 배경을 사용하지 않는 대화 내역 영역을 만든다.
	public PaperTranscript() {
		setOpaque(false);
	}

	// 종이 질감을 먼저 그리고 그 위에 대화 내역을 표시한다.
	@Override
	protected void paintComponent(Graphics graphics) {
		Graphics2D g = (Graphics2D) graphics.create();
		try {
			PaperTheme.paintPaper(g, getWidth(), getHeight());
		} finally {
			g.dispose();
		}
		super.paintComponent(graphics);
	}
}
