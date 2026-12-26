package com.actelion.research.datawarrior.help;

import javax.swing.*;
import javax.swing.text.BadLocationException;
import javax.swing.text.DefaultHighlighter;
import javax.swing.text.Highlighter;
import javax.swing.text.Utilities;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;

public class HighlightingEditorPane extends JEditorPane {

	private final Highlighter.HighlightPainter painter =
			new DefaultHighlighter.DefaultHighlightPainter(null);

	private Object tag;                       // handle of the current highlight
	private int start = -1, end = -1;         // range currently highlighted

	public HighlightingEditorPane() {
		MouseAdapter mouse = new MouseAdapter() {
			@Override public void mouseMoved(MouseEvent e)  { highlightLine(e.getPoint()); }
			@Override public void mouseExited(MouseEvent e) { clearHighlight(); }
		};
		addMouseListener(mouse);
		addMouseMotionListener(mouse);
	}

	private void highlightLine(Point p) {
		try {
			int pos = viewToModel2D(p);       // Java 9+
			if (pos < 0) { clearHighlight(); return; }

			int rowStart = Utilities.getRowStart(this, pos);
			int rowEnd = Utilities.getRowEnd(this, pos);
			Rectangle2D r = modelToView2D(pos);

			// viewToModel returns the NEAREST position, even in empty space
			if (rowStart < 0 || rowEnd < 0 || r == null
					|| p.y < r.getMinY() || p.y >= r.getMaxY()) {
				clearHighlight();
				return;
			}

			// include the line break, so that empty lines show something
			rowEnd = Math.min(rowEnd + 1, getDocument().getLength());

			if (rowStart == start && rowEnd == end) return;

			if (tag == null) {
				tag = getHighlighter().addHighlight(rowStart, rowEnd, painter);
			} else {
				getHighlighter().changeHighlight(tag, rowStart, rowEnd);
			}
			start = rowStart;
			end = rowEnd;
		} catch (BadLocationException ex) {
			clearHighlight();
		}
	}

	private void clearHighlight() {
		if (tag != null) {
			getHighlighter().removeHighlight(tag);
			tag = null;
			start = end = -1;
		}
	}

	@Override
	public void setText(String text) {
		clearHighlight();
		super.setText(text);
	}
}