package GUI;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.image.BufferedImage;
import javax.swing.JPanel;

public class PaperPanel extends JPanel {
	private static final long serialVersionUID = 1L;

	public enum Surface { PAPER, LINEN, LIST }

	private final Surface surface;

	// 기본 종이 표면을 사용하는 패널을 만든다.
	public PaperPanel() {
		surface = Surface.PAPER;
		setBackground(PaperTheme.PANEL);
	}

	// 지정한 배치 방식과 표면을 사용하는 패널을 만든다.
	public PaperPanel(LayoutManager layout, Surface surface) {
		super(layout);
		this.surface = surface;
		setBackground(PaperTheme.PANEL);
	}

	// 종이 배경 위에 표면에 맞는 리넨이나 목록 이미지를 그린다.
	@Override
	protected void paintComponent(Graphics graphics) {
		super.paintComponent(graphics);
		Graphics2D g = (Graphics2D) graphics.create();
		try {
			PaperTheme.paintPaper(g, getWidth(), getHeight());
			BufferedImage artwork = switch (surface) {
				case PAPER -> null;
				case LINEN -> PaperTheme.LINEN;
				case LIST -> PaperTheme.LIST;
			};
			PaperTheme.drawArtwork(g, artwork, getWidth(), getHeight());
			if (surface == Surface.LIST) {
				// 스티치 테두리는 남겨 두고 항목 구분선은 실제 행 위치에 그리도록 한다.
				g.clipRect(9, 12, Math.max(0, getWidth() - 18), Math.max(0, getHeight() - 24));
				PaperTheme.paintPaper(g, getWidth(), getHeight());
			}
		} finally {
			g.dispose();
		}
	}
}
