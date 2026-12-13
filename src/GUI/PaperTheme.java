package GUI;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.TexturePaint;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URL;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.border.Border;

public final class PaperTheme {
	public static final Color PANEL = new Color(0xFFF4DF);
	public static final Color TEXT = new Color(0x4C2C1C);
	public static final Color CONTROL = new Color(0xA44825);
	public static final Color OUTLINE = new Color(0xB88B61);
	public static final Color LINK = new Color(0x8A371B);
	public static final Color SELECTION = new Color(0xF1D4B0);
	public static final Color OWN_MESSAGE = new Color(0xF5D1AF);
	public static final Color OTHER_MESSAGE = new Color(0xFAE6C7);
	public static final Color RUNNING = new Color(0x426238);
	public static final Font BODY = new Font("HY엽서M", Font.PLAIN, 14);
	public static final Font ROOMTEXT = new Font("SansSerif", Font.PLAIN, 15);
	public static final Font HEADING = BODY.deriveFont(Font.BOLD, 16f);
	public static final Border PANEL_BORDER = BorderFactory.createLineBorder(OUTLINE);
	public static final Border INSET = BorderFactory.createEmptyBorder(12, 12, 12, 12);
	public static final Border FIELD_BORDER = BorderFactory.createEmptyBorder(6, 14, 6, 14);

	private static final System.Logger LOGGER = System.getLogger(PaperTheme.class.getName());
	private static final TexturePaint PAPER = paperTexture();
	static final BufferedImage FIELD = artwork("field.png", new Rectangle(54, 232, 2064, 266));
	static final BufferedImage LIST = artwork("list.png", new Rectangle(74, 78, 874, 1370));
	static final BufferedImage LINEN = artwork("linen.png", new Rectangle(40, 218, 2092, 290));
	private static final BufferedImage SEAL = artwork("seal.png", new Rectangle(56, 62, 1122, 1122));

	// 테마 클래스의 인스턴스 생성을 막는다.
	private PaperTheme() {}

	// 지정한 영역을 종이 질감으로 채운다.
	static void paintPaper(Graphics2D graphics, int width, int height) {
		graphics.setPaint(PAPER);
		graphics.fillRect(0, 0, width, height);
	}

	// 이미지가 있으면 지정한 너비와 높이로 그린다.
	static void drawArtwork(Graphics graphics, BufferedImage artwork, int width, int height) {
		if (artwork == null) return;
		Graphics2D g = (Graphics2D) graphics.create();
		try {
			g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
			g.drawImage(artwork, 0, 0, width, height, null);
		} finally {
			g.dispose();
		}
	}

	// 전송 버튼에 밀랍 봉인 아이콘을 적용하고 기존 문구는 도움말과 접근성 이름으로 남긴다.
	static void useSendSeal(JButton button) {
		if (SEAL == null) return;
		int size = 52;
		BufferedImage icon = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = icon.createGraphics();
		try {
			drawArtwork(g, SEAL, size, size);
		} finally {
			g.dispose();
		}
		BufferedImage disabledIcon = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
		g = disabledIcon.createGraphics();
		try {
			g.setComposite(AlphaComposite.SrcOver.derive(0.45f));
			g.drawImage(icon, 0, 0, null);
		} finally {
			g.dispose();
		}
		button.setIcon(new ImageIcon(icon));
		button.setDisabledIcon(new ImageIcon(disabledIcon));
		button.setToolTipText(button.getText());
		button.getAccessibleContext().setAccessibleName(button.getText());
		button.setText(null);
		button.setOpaque(false);
		button.setBorder(BorderFactory.createEmptyBorder(1, 2, 1, 2));
	}

	// 종이 이미지를 반복해서 그릴 수 있는 배경 질감으로 만든다.
	private static TexturePaint paperTexture() {
		BufferedImage source = load("paper.png");
		BufferedImage tile = new BufferedImage(420, 746, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = tile.createGraphics();
		try {
			g.setColor(PANEL);
			g.fillRect(0, 0, tile.getWidth(), tile.getHeight());
			drawArtwork(g, source, tile.getWidth(), tile.getHeight());
		} finally {
			g.dispose();
		}
		return new TexturePaint(tile, new Rectangle(0, 0, tile.getWidth(), tile.getHeight()));
	}

	// 이미지를 지정한 영역으로 잘라 흰 배경에 가까운 픽셀을 반투명하거나 투명하게 처리한다.
	private static BufferedImage artwork(String name, Rectangle crop) {
		BufferedImage source = load(name);
		if (source == null) return null;
		Rectangle area = crop.intersection(new Rectangle(source.getWidth(), source.getHeight()));
		BufferedImage image = new BufferedImage(area.width, area.height, BufferedImage.TYPE_INT_ARGB);
		int[] pixels = source.getRGB(area.x, area.y, area.width, area.height, null, 0, area.width);
		for (int i = 0; i < pixels.length; i++) {
			int rgb = pixels[i];
			int minimum = Math.min(rgb >> 16 & 0xff, Math.min(rgb >> 8 & 0xff, rgb & 0xff));
			int alpha = Math.clamp((250 - minimum) * 255 / 17, 0, 255);
			pixels[i] = (alpha << 24) | (rgb & 0xffffff);
		}
		image.setRGB(0, 0, area.width, area.height, pixels, 0, area.width);
		return image;
	}

	// 지정한 이미지 리소스를 읽고 불러올 수 없으면 경고를 기록한다.
	private static BufferedImage load(String name) {
		URL resource = PaperTheme.class.getResource("art/" + name);
		if (resource != null) {
			try {
				BufferedImage image = ImageIO.read(resource);
				if (image != null) return image;
			} catch (IOException e) {
				LOGGER.log(System.Logger.Level.WARNING, "Unable to load UI artwork " + name, e);
				return null;
			}
		}
		LOGGER.log(System.Logger.Level.WARNING, "Missing UI artwork " + name);
		return null;
	}
}
