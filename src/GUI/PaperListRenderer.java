package GUI;

import java.awt.Component;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JList;
import javax.swing.border.Border;

public class PaperListRenderer extends DefaultListCellRenderer {
	private static final long serialVersionUID = 1L;
	private static final Border ROW = BorderFactory.createCompoundBorder(
			BorderFactory.createMatteBorder(0, 0, 1, 0, PaperTheme.OUTLINE),
			BorderFactory.createEmptyBorder(0, 7, 0, 7));

	// 목록 항목에 구분선을 적용하고 선택 및 포커스 상태에 맞춰 표시한다.
	@Override
	public Component getListCellRendererComponent(JList<?> list, Object value, int index,
			boolean selected, boolean focused) {
		super.getListCellRendererComponent(list, value, index, selected, focused);
		setOpaque(selected);
		setBorder(focused ? BorderFactory.createCompoundBorder(getBorder(), ROW) : ROW);
		return this;
	}
}
