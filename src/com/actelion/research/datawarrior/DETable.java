/*
 * Copyright 2017 Idorsia Pharmaceuticals Ltd., Hegenheimermattweg 91, CH-4123 Allschwil, Switzerland
 *
 * This file is part of DataWarrior.
 *
 * DataWarrior is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of
 * the License, or (at your option) any later version.
 *
 * DataWarrior is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
 * without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 * You should have received a copy of the GNU General Public License along with DataWarrior.
 * If not, see http://www.gnu.org/licenses/.
 *
 * @author Thomas Sander
 */

package com.actelion.research.datawarrior;

import com.actelion.research.chem.StereoMolecule;
import com.actelion.research.chem.io.CompoundTableConstants;
import com.actelion.research.chem.reaction.Reaction;
import com.actelion.research.datawarrior.task.table.DETaskJumpToReferenceRow;
import com.actelion.research.gui.dnd.MoleculeTransferable;
import com.actelion.research.gui.dnd.ReactionTransferable;
import com.actelion.research.gui.editor.SwingEditorDialog;
import com.actelion.research.gui.hidpi.HiDPIHelper;
import com.actelion.research.gui.hidpi.HiDPIIconButton;
import com.actelion.research.gui.swing.SwingCursorHelper;
import com.actelion.research.gui.table.JTableWithRowNumbers;
import com.actelion.research.table.CompoundTableChemistryCellRenderer;
import com.actelion.research.table.LookupURLBuilder;
import com.actelion.research.table.MultiLineCellRenderer;
import com.actelion.research.table.model.*;
import com.actelion.research.table.view.CellDecorationPainter;
import com.actelion.research.table.view.VisualizationColor;
import com.actelion.research.util.DoubleFormat;
import info.clearthought.layout.TableLayout;

import javax.swing.*;
import javax.swing.event.TableModelEvent;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.event.*;
import java.io.Serial;
import java.util.ArrayList;
import java.util.TreeMap;
import java.util.regex.PatternSyntaxException;

public class DETable extends JTableWithRowNumbers implements ActionListener,ComponentListener,CompoundTableListener {
	@Serial
	private static final long serialVersionUID = 0x20060904;

	public static final int DEFAULT_FONT_SIZE = 12;
	private static final Color LOOKUP_COLOR = new Color(99, 99, 156);
	private static final Color EMBEDDED_DETAIL_COLOR = new Color(108, 156, 99);
	private static final Color REFERENCED_DETAIL_COLOR = new Color(156, 99, 99);
	public static final double ZOOM_STEP = 1.15;
	private static final double MIN_ZOOM = 0.1;
	private static final double MAX_ZOOM = 5.0;

	private final Frame mParentFrame;
	private final DEMainPane mMainPane;
	private JScrollPane mScrollPane;
	private CompoundRecord mCurrentRecord;
	private TreeMap<String,Integer> mNonExpandedColumnSizes/*,mHiddenColumnSizes*/;
	private final TreeMap<String,DEHiddenColumn> mHiddenColumnMap;
	private TreeMap<String,Color> mColumnGroupToColorMap;
	private JButton mJumpButton, mExpandButton, mSearchButton;
	private Object mDraggedObject;
	private final JTextField mTextFieldSearch;
	private final JWindow mSearchControls;
	private Point mSearchPopupLocation;
	private final DEColumnOrder mIntendedColumnOrder;
	private int mPreviousClickableCellColumn, mPreviousClickableCellVisRow;
	private double mZoom = 1.0;

	public DETable(Frame parentFrame, DEMainPane mainPane, ListSelectionModel sm) {
		super(mainPane.getTableModel(), null, sm);
		setShowHorizontalLines(false);

		mParentFrame = parentFrame;
		mMainPane = mainPane;
		mainPane.getTableModel().addCompoundTableListener(this);
		mainPane.getTableModel().addHighlightListener(e -> setHighlightedRow(mainPane.getTableModel().getHighlightedRowIndex(), false));
		addHighlightListener(row -> mainPane.getTableModel().setHighlightedRow(row));

		mPreviousClickableCellVisRow = -1;
		mPreviousClickableCellColumn = -1;

		// to eliminate the disabled default action of the JTable when typing menu-V
		getInputMap(JTable.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_V, Toolkit.getDefaultToolkit().getMenuShortcutKeyMask()), "none");

		// to eliminate the default action of the JTable when typing menu-C that the higher level DataWarrior menu can take over (and include the header line when copying)
		getInputMap(JTable.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_C, Toolkit.getDefaultToolkit().getMenuShortcutKeyMask()), "none");

		getInputMap(JTable.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "editCell");
		getActionMap().put("editCell", new AbstractAction() {
			@Override
			public void actionPerformed(ActionEvent e) {
				if (getSelectedRowCount() == 1
						&& getSelectedColumnCount() == 1) {
					int selectedRow = getSelectedRow();
					final CompoundRecord record = mainPane.getTableModel().getRecord(selectedRow);
					int column = convertTotalColumnIndexFromView(getSelectedColumn());
					editCell(record, column);
					SwingUtilities.invokeLater(() -> {
						if (mainPane.getTableModel().isVisible(record))
							getSelectionModel().setSelectionInterval(selectedRow, selectedRow);
					});
				}
			}
		});

		// Ctrl + mouse wheel zooms the table, the mouse wheel alone scrolls as before
		addMouseWheelListener(e -> {
			if (e.isControlDown()) {
				if (e.getWheelRotation() < 0)
					zoom(ZOOM_STEP);
				else if (e.getWheelRotation() > 0)
					zoom(1.0 / ZOOM_STEP);
				e.consume();
				}
			else {
				Container scrollPane = SwingUtilities.getAncestorOfClass(JScrollPane.class, DETable.this);
				if (scrollPane != null)
					scrollPane.dispatchEvent(SwingUtilities.convertMouseEvent(DETable.this, e, scrollPane));
				}
			});

		mCurrentRecord = mainPane.getTableModel().getActiveRow();

		mIntendedColumnOrder = new DEColumnOrder(mainPane.getTableModel(), getColumnModel());
		mHiddenColumnMap = new TreeMap<>();

		setFontSize(DEFAULT_FONT_SIZE);

		// JTable() calls setModel() causing updating table renderers, which sets the correct row height.
		// Then it calls initializeLocalVars() to set the row height back to 16. Thus, we need to correct again...
		updateRowHeight();

		setDragEnabled(true);
		setDropMode(DropMode.ON);   // change drag cell selection behaviour to drag cell content
		setTransferHandler(new TransferHandler(null) {
			@Override
			public int getSourceActions(JComponent c) {
				return COPY_OR_MOVE;
			}

			@Override
			public Transferable createTransferable(JComponent c) {
				if (mDraggedObject instanceof Reaction)
					return new ReactionTransferable(new Reaction((Reaction)mDraggedObject));
				if (mDraggedObject instanceof StereoMolecule)
					return new MoleculeTransferable(((StereoMolecule)mDraggedObject).getCompactCopy());
				else
					return new StringSelection((String)mDraggedObject);
			}

			@Override
			public void exportDone(JComponent c, Transferable t, int action) {
				mDraggedObject = null;
//				if (action == MOVE)
//					removeCellContent();
			}
		});

		addMouseMotionListener(new MouseMotionAdapter() {
			@Override
			public void mouseMoved(MouseEvent e) {
				updateClickableCellsAfterMouseMotion(e.getPoint());
				setCursor(SwingCursorHelper.getCursor(
						isClickableCell(e.getPoint()) && getClickableCellEntry(e.getPoint()) != null ?
								SwingCursorHelper.cPointedHandCursor
						: isSelectedFilledCell(e.getPoint()) ? SwingCursorHelper.cHandCursor
						: SwingCursorHelper.cPointerCursor));
			}
		});

		addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				if (!isClickableCell(e.getPoint()) || getClickableCellEntry(e.getPoint()) == null)
					setCursor(SwingCursorHelper.getCursor(e.getButton() == MouseEvent.BUTTON1 ?
							SwingCursorHelper.cFistCursor : SwingCursorHelper.cPointerCursor));
				}

			@Override
			public void mouseClicked(MouseEvent e) {
				Point p = e.getPoint();
				if (isClickableCell(p) && getClickableCellEntry(p) != null) {
					int column = convertTotalColumnIndexFromView(columnAtPoint(p));
					String entry = getClickableCellEntry(p).entry;
					if (entry != null) {
						int entryNo = getClickableCellEntry(p).entryNo;
						CompoundTableModel tableModel = (CompoundTableModel)getModel();
						String url = new LookupURLBuilder(tableModel).getURL(rowAtPoint(p), column, entry, entryNo);
						if (url != null)
							DELinkOpener.open(DETable.this, url);
						}
					}
				else if (isSelectedFilledCell(e.getPoint())) {
					setCursor(SwingCursorHelper.getCursor(SwingCursorHelper.cHandCursor));
					}
				}

			@Override
			public void mouseExited(MouseEvent e) {
				setCursor(SwingCursorHelper.getCursor(SwingCursorHelper.cPointerCursor));
				}
			});

		mTextFieldSearch = new JTextField(6);
		int gap = HiDPIHelper.scale(2);
		double[][] size = {{gap, TableLayout.PREFERRED, gap}, {gap, TableLayout.PREFERRED, gap}};
		mSearchControls = new JWindow(mParentFrame);
		mSearchControls.getContentPane().setLayout(new TableLayout(size));
		mSearchControls.getContentPane().add(mTextFieldSearch, "1,1");

		mTextFieldSearch.addKeyListener(new KeyAdapter() {
			@Override
			public void keyTyped(KeyEvent e) {
				if (e.getKeyChar() == KeyEvent.VK_ESCAPE) {
					mTextFieldSearch.setText("");
					filterColumnVisibility("");
					hideSearchControls();
				}
				super.keyTyped(e);
				SwingUtilities.invokeLater(() -> {
					String s = mTextFieldSearch.getText();
					filterColumnVisibility(s);
					} );
				}
			} );

		SwingUtilities.invokeLater(() -> createTopLeftButtons());
		SwingUtilities.invokeLater(() -> createTopRightButton());
		}

	public void editCell(CompoundRecord record, int valueColumn) {
		CompoundTableModel tableModel = (CompoundTableModel)getModel();
		String columnType = tableModel.getColumnSpecialType(valueColumn);
		if (columnType == null) {
			byte[] bytes = (byte[])record.getData(valueColumn);
			String oldValue = (bytes == null) ? "" : new String(bytes);
			DEMultiLineTextDialog dialog = new DEMultiLineTextDialog(mParentFrame, "Edit '" + tableModel.getColumnTitle(valueColumn) + "'", oldValue);
			String newValue = dialog.getNewValue();
			if (newValue != null) {
				if (tableModel.isColumnTypeRangeCategory(valueColumn)
						&& !tableModel.getNativeCategoryList(valueColumn).containsString(newValue)) {
					JOptionPane.showMessageDialog(mParentFrame, "For columns that contain range categories, you need to type an existing range.");
				} else {
					record.setData(newValue.isEmpty() ? null : newValue.getBytes(), valueColumn, true);
					tableModel.finalizeChangeCell(record, valueColumn);
				}
			}
		} else if (columnType.equals(CompoundTableModel.cColumnTypeIDCode)) {
			StereoMolecule oldMol = tableModel.getChemicalStructure(record, valueColumn, CompoundTableModel.ATOM_COLOR_MODE_EXPLICIT, null);
			SwingEditorDialog dialog = new SwingEditorDialog(mParentFrame, oldMol);
			applyCustomProperties(dialog, valueColumn);
			dialog.setTitle("Edit '" + tableModel.getColumnTitle(valueColumn) + "'");
			if (tableModel.getChildColumn(valueColumn, CompoundTableConstants.cColumnTypeAtomColorInfo) != -1)
				dialog.getDrawArea().setAtomColorSupported(true);
			dialog.setVisible(true);
			if (!dialog.isCancelled()) {
				if (tableModel.setChemicalStructure(record, dialog.getStructure(), valueColumn))
					tableModel.finalizeChangeCell(record, valueColumn);
			}
		} else if (columnType.equals(CompoundTableModel.cColumnTypeRXNCode)) {
			Reaction oldRxn = tableModel.getChemicalReaction(record, valueColumn, CompoundTableModel.ATOM_COLOR_MODE_EXPLICIT);
			SwingEditorDialog dialog = new SwingEditorDialog(mParentFrame, oldRxn);
			applyCustomProperties(dialog, valueColumn);
			dialog.setTitle("Edit '" + tableModel.getColumnTitle(valueColumn) + "'");
			dialog.setVisible(true);
			if (!dialog.isCancelled()) {
				Reaction newRxn = dialog.getReactionAndDrawings();

				// rescue catalysts, because the editor doesn't handle them
				if (newRxn != null && oldRxn != null)
					for (int i = 0; i<oldRxn.getCatalysts(); i++)
						newRxn.addCatalyst(oldRxn.getCatalyst(i));
				if (tableModel.setChemicalReaction(record, newRxn, valueColumn))
					tableModel.finalizeChangeCell(record, valueColumn);
			}
		}
	}

	private void applyCustomProperties(SwingEditorDialog editorDialog, int column) {
		String displayMode = ((CompoundTableModel)getModel()).getColumnProperty(column, CompoundTableConstants.cColumnPropertyChemistryDisplayMode);
		if (displayMode != null) {
			try {
				int mode = displayMode.startsWith("0x") ? Integer.parseInt(displayMode.substring(2), 16) : Integer.parseInt(displayMode);
				editorDialog.getDrawArea().setDisplayMode(mode);
			}
			catch (NumberFormatException nfe) { nfe.printStackTrace(); }
		}
		String labelSize = ((CompoundTableModel)getModel()).getColumnProperty(column, CompoundTableConstants.cColumnPropertyChemistryTextSize);
		if (labelSize != null)
			try {
				editorDialog.getDrawArea().setTextSizeFactor(Double.parseDouble(labelSize));
			}
			catch (NumberFormatException nfe) { nfe.printStackTrace(); }
	}

	@Override
	public void processMouseEvent(MouseEvent e) {
		if (e.getID() == MouseEvent.MOUSE_PRESSED)
			mDraggedObject = getDraggedObject(e.getPoint());

		super.processMouseEvent(e);
	}

	private Object getDraggedObject(Point p) {
		int row = rowAtPoint(p);
		int col = columnAtPoint(p);

		if (!isCellSelected(row, col))
			return null;

		CompoundTableModel tableModel = (CompoundTableModel)getModel();
		int column = convertTotalColumnIndexFromView(col);
		CompoundRecord record = tableModel.getRecord(row);
		if (tableModel.isColumnTypeReaction(column))
			return tableModel.getChemicalReaction(record, column, CompoundTableModel.ATOM_COLOR_MODE_NONE);
		if (tableModel.isColumnTypeStructure(column))
			return tableModel.getChemicalStructure(record, column, CompoundTableModel.ATOM_COLOR_MODE_NONE, null);
		else if (tableModel.getColumnSpecialType(column) == null)
			return tableModel.encodeData(record, column);

		return null;
		}

	private boolean isClickableCell(Point p) {
		int row = rowAtPoint(p);
		int col = columnAtPoint(p);
		return isClickableCell(row, convertTotalColumnIndexFromView(col));
		}

	private void updateClickableCellsAfterMouseMotion(Point p) {
		int row = rowAtPoint(p);
		int col = columnAtPoint(p);
		int column = convertTotalColumnIndexFromView(col);
		boolean isClickableCell = isClickableCell(row, column);

		if (mPreviousClickableCellVisRow != -1
		 && (mPreviousClickableCellVisRow != row || mPreviousClickableCellColumn != column)) {
			int previousCol = convertTotalColumnIndexToView(mPreviousClickableCellColumn);
			((MultiLineCellRenderer)getColumnModel().getColumn(previousCol).getCellRenderer()).setMouseLocation(10000, 10000, mPreviousClickableCellVisRow);
			repaint(getCellRect(mPreviousClickableCellVisRow, previousCol, false));
			mPreviousClickableCellVisRow = -1;
			mPreviousClickableCellColumn = -1;
			}

		if (isClickableCell) {
			Rectangle cellRect = getCellRect(row, col, false);
			((MultiLineCellRenderer)getColumnModel().getColumn(col).getCellRenderer()).setMouseLocation(p.x - cellRect.x, p.y - cellRect.y, row);
			repaint(cellRect);
			mPreviousClickableCellVisRow = row;
			mPreviousClickableCellColumn = column;
			}
		}

	private boolean isClickableCell(int row, int column) {
		if (row == -1)
			return false;
		CompoundTableModel tableModel = (CompoundTableModel)getModel();
		return tableModel.getRecord(row).getData(column) != null && new LookupURLBuilder(tableModel).hasURL(row, column);
		}

	private boolean isFilledCell(int row, int column) {
		CompoundTableModel tableModel = (CompoundTableModel)getModel();
		String value = tableModel.encodeData(tableModel.getRecord(row), column);
		return value != null && !value.trim().isEmpty();
		}

	/**
	 * Selects the given visible rows and view columns and nothing else and scrolls the lead cell into view.
	 */
	private void selectCells(boolean[] isSelectedRow, int[] viewColumn, int leadRow, int leadViewColumn) {
		ListSelectionModel rowSelectionModel = getSelectionModel();
		rowSelectionModel.setValueIsAdjusting(true);
		rowSelectionModel.clearSelection();
		for (int row=0; row<isSelectedRow.length; row++) {
			if (isSelectedRow[row]) {
				int lastRow = row;
				while (lastRow+1 < isSelectedRow.length && isSelectedRow[lastRow+1])
					lastRow++;
				rowSelectionModel.addSelectionInterval(row, lastRow);
				row = lastRow;
				}
			}
		rowSelectionModel.setValueIsAdjusting(false);

		ListSelectionModel columnSelectionModel = getColumnModel().getSelectionModel();
		columnSelectionModel.setValueIsAdjusting(true);
		columnSelectionModel.clearSelection();
		for (int column:viewColumn)
			columnSelectionModel.addSelectionInterval(column, column);
		columnSelectionModel.setValueIsAdjusting(false);

		if (leadRow != -1 && leadViewColumn != -1)
			scrollRectToVisible(getCellRect(leadRow, leadViewColumn, true));
		repaint();
		}

	/**
	 * Selects and shows the last (or first) non-empty cell of a column.
	 * @param viewColumn
	 * @param last
	 * @return row of the cell or -1, if the column has no non-empty cell
	 */
	public int goToFilledCell(int viewColumn, boolean last) {
		int column = convertTotalColumnIndexFromView(viewColumn);
		int rowCount = getRowCount();
		for (int i=0; i<rowCount; i++) {
			int row = last ? rowCount-1-i : i;
			if (isFilledCell(row, column)) {
				boolean[] isSelectedRow = new boolean[rowCount];
				isSelectedRow[row] = true;
				selectCells(isSelectedRow, new int[] { viewColumn }, row, viewColumn);
				return row;
				}
			}
		return -1;
		}

	/**
	 * Selects all non-empty cells of a column.
	 * @return number of selected cells
	 */
	public int selectFilledCellsOfColumn(int viewColumn) {
		int column = convertTotalColumnIndexFromView(viewColumn);
		boolean[] isSelectedRow = new boolean[getRowCount()];
		int count = 0;
		int firstRow = -1;
		for (int row=0; row<isSelectedRow.length; row++) {
			if (isFilledCell(row, column)) {
				isSelectedRow[row] = true;
				if (firstRow == -1)
					firstRow = row;
				count++;
				}
			}
		selectCells(isSelectedRow, count == 0 ? new int[0] : new int[] { viewColumn }, firstRow, viewColumn);
		return count;
		}

	/**
	 * Selects all non-empty cells of a row.
	 * @return number of selected cells
	 */
	public int selectFilledCellsOfRow(int row) {
		ArrayList<Integer> columnList = new ArrayList<>();
		for (int viewColumn=0; viewColumn<getColumnCount(); viewColumn++)
			if (isFilledCell(row, convertTotalColumnIndexFromView(viewColumn)))
				columnList.add(viewColumn);
		int[] viewColumn = new int[columnList.size()];
		for (int i=0; i<viewColumn.length; i++)
			viewColumn[i] = columnList.get(i);
		boolean[] isSelectedRow = new boolean[getRowCount()];
		isSelectedRow[row] = (viewColumn.length != 0);
		selectCells(isSelectedRow, viewColumn, row, viewColumn.length == 0 ? -1 : viewColumn[0]);
		return viewColumn.length;
		}

	/**
	 * Extends the cell selection to all columns of the selected rows.
	 */
	public void selectAllCellsOfSelectedRows() {
		if (getSelectedRowCount() != 0 && getColumnCount() != 0)
			setColumnSelectionInterval(0, getColumnCount()-1);
		}

	/**
	 * Extends the cell selection to all visible rows of the selected columns.
	 */
	public void selectAllCellsOfSelectedColumns() {
		if (getSelectedColumnCount() != 0 && getRowCount() != 0)
			setRowSelectionInterval(0, getRowCount()-1);
		}

	private MultiLineCellRenderer.CellEntry getClickableCellEntry(Point p) {
		int row = rowAtPoint(p);
		int col = columnAtPoint(p);
		TableColumn tc = getColumnModel().getColumn(col);
		return ((MultiLineCellRenderer)tc.getCellRenderer()).getClickableEntryUnderMouse(row);
		}

	private boolean isSelectedFilledCell(Point p) {
		int row = rowAtPoint(p);
		int col = columnAtPoint(p);
		if (!isCellSelected(row, col))
			return false;

		CompoundTableModel tableModel = (CompoundTableModel)getModel();
		int column = convertTotalColumnIndexFromView(col);
		CompoundRecord record = tableModel.getRecord(row);
		return record.getData(column) != null;
	}

	private void updateRowHeight() {
		int rowHeight = 16;
		for (int viewColumn = 0; viewColumn<getColumnCount(); viewColumn++)
			rowHeight = Math.max(rowHeight, getPreferredRowHeight(viewColumn));
		setRowHeight(HiDPIHelper.scale(rowHeight));
	}

	private int getPreferredRowHeight(int viewColumn) {
		int column = convertTotalColumnIndexFromView(viewColumn);
		if (((CompoundTableModel)getModel()).getColumnSpecialType(column) != null)
			return 80;
		return ((CompoundTableModel)getModel()).isMultiLineColumn(column) ? 40 : 16;
	}

	/**
	 * @return font size of parent table devided by UI scaling factor
	 */
	@Override
	public int getFontSize() {
		return Math.round(super.getFontSize() / HiDPIHelper.getUIScaleFactor());
	}

	/**
	 * @param fontSize font size not including UI scaling factor
	 */
	@Override
	public void setFontSize(int fontSize) {
		super.setFontSize(HiDPIHelper.scale(fontSize));
		}

	/**
	 * @return current zoom factor of row height and column widths relative to when the table was created
	 */
	public double getZoom() {
		return mZoom;
		}

	/**
	 * Scales row height and all column widths by the same factor, e.g. to see structures larger or more rows at once.
	 * The resulting zoom is kept between 10% and 500%.
	 * @param factor
	 */
	public void zoom(double factor) {
		double zoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, mZoom * factor));
		factor = zoom / mZoom;
		if (Math.abs(factor - 1.0) < 0.000001)
			return;

		mZoom = zoom;
		setRowHeight(Math.max(HiDPIHelper.scale(8), (int)Math.round(getRowHeight() * factor)));
		for (int i=0; i<getColumnModel().getColumnCount(); i++) {
			TableColumn column = getColumnModel().getColumn(i);
			int width = Math.max(HiDPIHelper.scale(12), (int)Math.round(column.getWidth() * factor));
			column.setPreferredWidth(width);
			column.setWidth(width);
			}
		revalidate();
		repaint();
		if (getTableHeader() != null)
			getTableHeader().resizeAndRepaint();

		// the row numbers must follow the new row height
		JScrollPane scrollPane = (JScrollPane)SwingUtilities.getAncestorOfClass(JScrollPane.class, this);
		if (scrollPane != null && scrollPane.getRowHeader() != null && scrollPane.getRowHeader().getView() != null) {
			scrollPane.getRowHeader().getView().revalidate();
			scrollPane.getRowHeader().getView().repaint();
			}
		}

	@Override
	public void updateUI() {
		super.updateUI();

		if (mSearchControls != null)
			SwingUtilities.updateComponentTreeUI(mSearchControls);

		SwingUtilities.invokeLater(() -> updateRowHeaderMinWidth() );
		}

	public void updateTableRenderers(boolean initializeColumnWidths) {
		int rowHeight = 16;
		for (int viewColumn=0; viewColumn<getColumnCount(); viewColumn++)
			rowHeight = Math.max(rowHeight, updateTableRenderer(viewColumn, initializeColumnWidths));
		setRowHeight(HiDPIHelper.scale(rowHeight));
		}

	@Override
	public void setRowHeight(int height) {
		super.setRowHeight(height);
		}

	private void createTopLeftButtons() {
		JPanel bp = new JPanel();
		bp.setBackground(UIManager.getColor("TableHeader.background"));
		double[][] size = {{TableLayout.FILL, TableLayout.PREFERRED, TableLayout.PREFERRED, TableLayout.FILL},{TableLayout.FILL}};
		bp.setLayout(new TableLayout(size));

		mJumpButton = new HiDPIIconButton("jumpTo.png", "Jump to reference row", "jump");
		mJumpButton.addActionListener(this);
		bp.add(mJumpButton, "1,0");

		mExpandButton = new HiDPIIconButton("expand.png", "Expand all columns", "expand");
		mExpandButton.addActionListener(this);
		bp.add(mExpandButton, "2,0");

		updateRowHeaderMinWidth();

		((JScrollPane)getParent().getParent()).setCorner(JScrollPane.UPPER_LEFT_CORNER, bp);
		}

	private void createTopRightButton() {
		JPanel bp = new JPanel();
		bp.setBackground(UIManager.getColor("TableHeader.background"));
		double[][] size = {{TableLayout.FILL},{TableLayout.FILL}};
		bp.setLayout(new TableLayout(size));

		mSearchButton = new HiDPIIconButton("search.png", "Filter table columns", "search");
		mSearchButton.addActionListener(this);
		bp.add(mSearchButton, "0,0");

		((JScrollPane)getParent().getParent()).setCorner(JScrollPane.UPPER_RIGHT_CORNER, bp);
		}

	/**
	 * Shows or hides a popup in the top left corner containing
	 * comboboxes for column selection and pruning bars.
	 */
	public void showSearchControls() {
		if (mSearchButton == null || !mSearchButton.isValid()) {
			// If the table view is set to front with a filled column search field from
			// DERuntimeProperties when opening a file, then it may happen that mSearchButton
			// is not existing yet, because adding the buttons is delayed in the DETable
			// constructor, because the parent JScollpane is not yet accessible.
			SwingUtilities.invokeLater(() -> showSearchControls());
			}
		else if (mSearchButton.isShowing()) {
			mSearchPopupLocation = mSearchButton.getLocationOnScreen();
			mSearchPopupLocation.translate(mSearchButton.getWidth(), 0);
			mSearchControls.pack();
			mSearchControls.setLocation(mSearchPopupLocation);
			mSearchControls.setVisible(true);
			mSearchControls.toFront();

			mParentFrame.addComponentListener(this);
			getParent().getParent().addComponentListener(this);	// this is the parent scrollpane
			}
		}

	public void hideSearchControls() {
		if (mSearchControls.isVisible()) {
			mSearchControls.setVisible(false);
			mParentFrame.removeComponentListener(this);
			removeComponentListener(this);
			return;
			}
		}

	@Override
	public void componentHidden(ComponentEvent e) {
		if (mSearchControls.isVisible())
			hideSearchControls();
		}

	@Override
	public void componentMoved(ComponentEvent e) {
		relocateSearchPopup();
		}

	@Override
	public void componentResized(ComponentEvent e) {
		relocateSearchPopup();
		}

	private void relocateSearchPopup() {
		if (!mSearchButton.isShowing()) {
			hideSearchControls();
			}
		else {
			mSearchPopupLocation = mSearchButton.getLocationOnScreen();
			mSearchPopupLocation.translate(mSearchButton.getWidth(), 0);
			mSearchControls.setLocation(mSearchPopupLocation);
			}
		}

	@Override
	public void componentShown(ComponentEvent e) {}

	private void updateRowHeaderMinWidth() {
		if (mJumpButton != null)
			setRowHeaderMinWidth(mJumpButton.getPreferredSize().width + mExpandButton.getPreferredSize().width);
		}

	public void scrollToRow(int row) {
		scrollRectToVisible(new Rectangle(0, row * getRowHeight(), getWidth(), getRowHeight()));
		}

	public void actionPerformed(ActionEvent e) {
		if (e.getActionCommand().equals("jump")) {
			new DETaskJumpToReferenceRow(mParentFrame, mMainPane).defineAndRun();
			return;
			}
		if (e.getActionCommand().equals("expand")) {
			CompoundTableModel tableModel = (CompoundTableModel)getModel();
			if (mNonExpandedColumnSizes == null) {
				mNonExpandedColumnSizes = new TreeMap<String,Integer>();
				for (int viewColumn=0; viewColumn<getColumnCount(); viewColumn++) {
					int column = convertTotalColumnIndexFromView(viewColumn);
					String key = tableModel.getColumnTitleNoAlias(column);
					int oldWidth = getColumnModel().getColumn(viewColumn).getPreferredWidth();
					mNonExpandedColumnSizes.put(key, oldWidth);
					String name = tableModel.getColumnTitle(column);
					int width = getFont().getSize() + SwingUtilities.computeStringWidth(getFontMetrics(getFont()), name);
					getColumnModel().getColumn(viewColumn).setPreferredWidth(Math.max(oldWidth, width));
					}
				}
			else {
				for (int viewColumn=0; viewColumn<getColumnCount(); viewColumn++) {
					int column = convertTotalColumnIndexFromView(viewColumn);
					String name = tableModel.getColumnTitleNoAlias(column);
					Integer width = mNonExpandedColumnSizes.get(name);
					if (width != null)
						getColumnModel().getColumn(viewColumn).setPreferredWidth(width);
					}
				mNonExpandedColumnSizes = null;
				}
			return;
			}
		if (e.getActionCommand().equals("search")) {
			if (mSearchControls.isVisible())
				hideSearchControls();
			else
				showSearchControls();
			}
		}

	/**
	 * @param viewColumn
	 * @return preferred row height (not corrected for HiDPI displays)
	 */
	private int updateTableRenderer(int viewColumn, boolean initializeColumnWidths) {
		int column = convertTotalColumnIndexFromView(viewColumn);
		TableColumn tc = getColumnModel().getColumn(viewColumn);

		String specialType = ((CompoundTableModel)getModel()).getColumnSpecialType(column);
		if (specialType != null) {
			TableCellRenderer renderer = tc.getCellRenderer();
			if (!(renderer instanceof CompoundTableChemistryCellRenderer)) {
				renderer = new CompoundTableChemistryCellRenderer();
				String displayMode = ((CompoundTableModel)getModel()).getColumnProperty(column, CompoundTableConstants.cColumnPropertyChemistryDisplayMode);
				if (displayMode != null) {
					try {
						int mode = displayMode.startsWith("0x") ? Integer.parseInt(displayMode.substring(2), 16) : Integer.parseInt(displayMode);
						((CompoundTableChemistryCellRenderer)renderer).setDisplayMode(mode);
						}
					catch (NumberFormatException nfe) { nfe.printStackTrace(); }
					}
				String labelSize = ((CompoundTableModel)getModel()).getColumnProperty(column, CompoundTableConstants.cColumnPropertyChemistryTextSize);
				if (labelSize != null)
					try {
						((CompoundTableChemistryCellRenderer)renderer).setTextSizeFactor(Double.parseDouble(labelSize));
						}
					catch (NumberFormatException nfe) { nfe.printStackTrace(); }
				((CompoundTableChemistryCellRenderer)renderer).setAlternateRowBackground(true);
				tc.setCellRenderer(renderer);
				}

			boolean isReaction = specialType.equals(CompoundTableModel.cColumnTypeRXNCode);
			((CompoundTableChemistryCellRenderer)renderer).setReaction(isReaction);

			if (initializeColumnWidths)
		   		tc.setPreferredWidth(HiDPIHelper.scale(isReaction ? 200 : 100));

			return 80;
			}

		CompoundTableModel tableModel = (CompoundTableModel)getModel();

		if (((CompoundTableModel)getModel()).isMultiLineColumn(column)) {
			if (!(tc.getCellRenderer() instanceof MultiLineCellRenderer)) {
				MultiLineCellRenderer renderer = new MultiLineCellRenderer();
				renderer.setAlternateRowBackground(true);
				renderer.setLookupURLBuilder(new LookupURLBuilder(tableModel));
				tc.setCellRenderer(renderer);
				}

			if (initializeColumnWidths)
				tc.setPreferredWidth(HiDPIHelper.scale(80));

			return 40;
			}

		if (!(tc.getCellRenderer() instanceof MultiLineCellRenderer)) {
			MultiLineCellRenderer renderer = new MultiLineCellRenderer();
			renderer.setLineWrap(false);
			renderer.setAlternateRowBackground(true);
			renderer.setLookupURLBuilder(new LookupURLBuilder(tableModel));
			tc.setCellRenderer(renderer);
			}

		if (initializeColumnWidths)
			tc.setPreferredWidth(HiDPIHelper.scale(80));

		return 16;
		}

	public void cleanup() {
		hideSearchControls();
		mSearchControls.dispose();
		mHiddenColumnMap.clear();
		mIntendedColumnOrder.cleanup();
		getModel().removeTableModelListener(this);
		((CompoundTableModel)getModel()).removeCompoundTableListener(this);
		}

	@Override
	public void paintComponent(Graphics g) {
			// Deleting large numbers of records at the end of an even larger table
			// causes sometimes paint() calls from which g.getClipBounds() and this.getBounds()
			// reflect the situation before the actual deletion while rowAtPoint() accesses the
			// new situation and thus returns -1. The standard implementation of TableUIs in various
			// LAFs repaints all(!!!) table rows. This may take minutes if we have some 100.000 rows
			// and must be prevented by the following.
		Rectangle clip = g.getClipBounds();
		Point upperLeft = clip.getLocation();
		Point lowerRight = new Point(clip.x + clip.width - 1, clip.y
				+ clip.height - 1);
		int rMin = rowAtPoint(upperLeft);
		int rMax = rowAtPoint(lowerRight);
		if (rMin == -1 && rMax == -1)
			return;

		CompoundTableModel tableModel = (CompoundTableModel)getModel();

		super.paintComponent(g);

		if (getColumnCount() != 0 && getRowCount() != 0) {
			int firstRow = 0;
			int lastRow = getRowCount()-1;

			if (mScrollPane != null) {
				Rectangle viewRect = mScrollPane.getViewport().getViewRect();
				int rowAtTop = rowAtPoint(new Point(0, viewRect.y));
				int rowAtBottom = rowAtPoint(new Point(0, viewRect.y + viewRect.height));
				firstRow = Math.max(firstRow, rowAtTop);
				lastRow = (rowAtBottom == -1) ? lastRow : Math.min(lastRow, rowAtBottom);
				}

			int[] firstAndLastColumn = getFirstAndLastColumn();

			for (int column=firstAndLastColumn[0]; column<=firstAndLastColumn[1]; column++) {
				int modelColumn = convertTotalColumnIndexFromView(column);

				int flagColumn = tableModel.getChildColumn(modelColumn, CompoundTableConstants.cColumnTypeFlagColors);
				if (flagColumn != -1) {
					for (int row=firstRow; row<=lastRow; row++) {
						byte[] bytes = (byte[])tableModel.getRecord(row).getData(flagColumn);
						if (bytes != null) {
							try {
								int flags = Integer.parseInt(new String(bytes));
								if (flags != 0)
									CellDecorationPainter.paintFlagTriangle(g, flags, getCellRect(row, column, true));
								}
							catch (NumberFormatException nfe) {}
							}
						}
					}

				int detailCount = tableModel.getColumnDetailCount(modelColumn);
				int lookupCount = tableModel.getColumnLookupCount(modelColumn);
				if (detailCount != 0 || lookupCount != 0) {
					int fontSize = HiDPIHelper.scale(7);
					g.setFont(g.getFont().deriveFont(Font.PLAIN, fontSize));
					for (int row=firstRow; row<=lastRow; row++) {
						Color color = LOOKUP_COLOR;	// lowest priority
						int count = 0;

						String[][] detail = tableModel.getRecord(row).getDetailReferences(modelColumn);
						if (detail != null) {
							for (int i=0; i<detail.length; i++) {
								if (detail[i] != null) {
									count += detail[i].length;
									if (!tableModel.getColumnDetailSource(modelColumn, i).equals(CompoundTableDetailHandler.EMBEDDED))
										color = REFERENCED_DETAIL_COLOR;
									else if (color == LOOKUP_COLOR)
										color = EMBEDDED_DETAIL_COLOR;
									}
								}
							}

						// if we have a lookup key we have potentially one detail per lookup-URL
						String[] key = tableModel.separateUniqueEntries(tableModel.encodeData(tableModel.getRecord(row), modelColumn));
						if (key != null)
							count += lookupCount * key.length;

						if (count != 0) {
							String detailString = ""+count;
							int stringWidth = g.getFontMetrics().stringWidth(detailString);
							int drawWidth = Math.max(stringWidth, HiDPIHelper.scale(12));
							Rectangle cellRect = getCellRect(row, column, false);
							g.setColor(color);
							g.fillRect(cellRect.x+cellRect.width-drawWidth, cellRect.y, drawWidth, HiDPIHelper.scale(9));
							g.setColor(Color.white);
							g.drawString(detailString, cellRect.x+cellRect.width-(drawWidth+stringWidth)/2, cellRect.y+fontSize);
							}
						}
					}
				}

			// draw red frame of current record
			if (mCurrentRecord != null) {
				for (int row=firstRow; row<=lastRow; row++) {
					if (((CompoundTableModel)getModel()).getRecord(row) == mCurrentRecord) {
						int tableWidth = getWidth();
						Rectangle cellRect = getCellRect(row, 0, false);
						g.setColor(Color.RED);
						int x1 = 0;
						int x2 = tableWidth-1;
						int y1 = cellRect.y -1;
						int y2 = cellRect.y + cellRect.height;
						for (int i=0; i<HiDPIHelper.scale(2); i++) {
							// it seems, we cannot use a drawRect, because drawRect coordinates are affected by rounding
							// artefacts when using y values above 500'000'000, which happens with millions of records!
							g.drawLine(x1, y1, x2, y1);
							g.drawLine(x1, y2, x2, y2);
							g.drawLine(x1, y1, x1, y2);
							g.drawLine(x2, y1, x2, y2);
							x1++;
							x2--;
							y1++;
							y2--;
						}
						break;
						}
					}
				}
			}
		}

	private int[] getFirstAndLastColumn() {
		int[] firstAndLastColumn = new int[2];
		firstAndLastColumn[1] = getColumnCount()-1;

		Rectangle viewRect = mScrollPane != null ?
				mScrollPane.getViewport().getViewRect() : new Rectangle(0, 0, getWidth(), getHeight());

		int columnAtLeft = columnAtPoint(new Point(viewRect.x, 0));
		int columnAtRight = columnAtPoint(new Point(viewRect.x + viewRect.width, 0));
		if (firstAndLastColumn[0] < columnAtLeft)
			firstAndLastColumn[0] = columnAtLeft;
		if (firstAndLastColumn[1] > columnAtRight && columnAtRight != -1)
			firstAndLastColumn[1] = columnAtRight;

		return firstAndLastColumn;
		}

	public void addNotify() {
		super.addNotify();

		if (getParent().getParent() instanceof JScrollPane)
			mScrollPane = (JScrollPane) getParent().getParent();
		}

	@Override
	protected JTableHeader createDefaultTableHeader() {
		return new JTableHeader(this.getColumnModel()) {
			@Serial
			private static final long serialVersionUID = 0x20110105;

			@Override
			public void paintComponent(Graphics g) {
				// This shouldn't be necessary, but without clearing the background we sometimes
				// have double buffering artefacts and see pixel content from other views in the background!
				// _TODO_ Check with >JRE8 and updated Substance LaF, whether this is still necessary:
				// Open worldfactbock and click a few table cells and see, whether table header shows artefacts!
//				g.setColor(getBackground());
//				g.fillRect(0,0, getWidth(), getHeight());
				// With JRE21 this seems no issue anymore. TLS 24-Oct-2024

				super.paintComponent(g);

				buildColumnGroupToColorMap();
				int[] firstAndLastColumn = getFirstAndLastColumn();

				// Draw colored lines on visible headers to indicate column groups!
				// (Using a custom header renderer to indicate column groups IS NOT AN OPTION,
				//  because the Substance LaF uses its own SubstanceDefaultTableCellHeaderRenderer.)
				for (int visColumn=firstAndLastColumn[0]; visColumn<=firstAndLastColumn[1]; visColumn++) {
					// While columns are removed, the column model may briefly contain a column, which the table model doesn't have anymore
					if (convertColumnIndexToModel(visColumn) >= getModel().getColumnCount())
						continue;

					int column = convertTotalColumnIndexFromView(visColumn);
					String groupNames = ((CompoundTableModel)getModel()).getColumnProperty(column, CompoundTableConstants.cColumnPropertyDisplayGroup);
					if (groupNames != null) {
						Rectangle rect = getTableHeader().getHeaderRect(visColumn);
						String[] groupName = groupNames.split(";");
						int gap = HiDPIHelper.scale(2);
						int x = rect.x+gap;
						int w = rect.width-2*gap;
						int count = groupName.length;
						int l = (w+count-1) / count;
						for (int i=0; i<groupName.length; i++) {
							Color color = mColumnGroupToColorMap.get(groupName[i]);
							g.setColor(color == null ? Color.GRAY : color);
							g.fillRect(x + w*i/count, rect.y+gap, l, gap);
							}
						}
					}
				}

			public String getToolTipText(MouseEvent e) {
				int visColumn = getTableHeader().columnAtPoint(e.getPoint());
				if (visColumn != -1) {
					CompoundTableModel model = (CompoundTableModel)getModel();
					int column = convertTotalColumnIndexFromView(visColumn);
					StringBuilder html = new StringBuilder("<html><b>"+model.getColumnTitleNoAlias(column)+"</b>");
					String alias = model.getColumnAlias(column);
					if (alias != null)
						html.append("<br><i>alias:</i> ").append(alias);
					String group = model.getColumnProperty(column, CompoundTableConstants.cColumnPropertyDisplayGroup);
					if (group != null) {
						String pluralS = group.indexOf(';') == -1 ? "" : "s";
						html.append("<br><i>column group").append(pluralS).append(":</i> ").append(group);
						}
					String description = model.getColumnDescription(column);
					if (description != null)
						html.append("<br><i>description:</i> ").append(description);
					String formula = model.getColumnProperty(column, CompoundTableConstants.cColumnPropertyFormula);
					if (formula != null)
						html.append("<br><i>Formula used:</i> ").append(formula);
					html.append("<br><i>perceived data type:</i> ");
					if (model.isColumnTypeStructure(column))
						html.append("chemical structure");
					else if (model.isColumnTypeReaction(column))
						html.append("chemical reaction");
					else if (model.isColumnTypeDouble(column))
						html.append("numerical");
					else if (model.isColumnTypeString(column))
						html.append("text");
					if (model.isColumnTypeCategory(column)) {
						html.append(" categories:").append(model.getCategoryCount(column));
						if (model.isColumnTypeRangeCategory(column))
							html.append(" (ranges)");
						}
					if (model.isColumnTypeDate(column))
						html.append(" (date values)");
					if (model.getCategoryCustomOrder(column) != null)
						html.append("<br>Column has custom order of categories.");
					if (model.isLogarithmicViewMode(column))
						html.append("<br>Values are interpreted logarithmically.");
					if (model.isColumnDataComplete(column))
						html.append("<br>Column does not contain empty values.");
					else
						html.append("<br>Column contains empty values.");
					if (model.isColumnDataUnique(column))
						html.append("<br>Column contains single, unique values.");
					else
						html.append("<br>Column contains duplicate values.");
					if (model.isMultiEntryColumn(column))
						html.append("<br>Some cells contain multiple values.");
					if (model.isMultiLineColumn(column))
						html.append("<br>Some cells contain multiple lines.");
					if (model.getColumnDetailCount(column) != 0)
						html.append("<br>Column has ").append(model.getColumnDetailCount(column)).append(" associated details.");
					if (model.getColumnSummaryMode(column) != CompoundTableModel.cSummaryModeNormal) {
						html.append("<br>Of multiple numerical values only the <b>");
						html.append(model.getColumnSummaryMode(column) == CompoundTableModel.cSummaryModeMean ? " mean"
								  : model.getColumnSummaryMode(column) == CompoundTableModel.cSummaryModeMedian ? " median"
								  : model.getColumnSummaryMode(column) == CompoundTableModel.cSummaryModeMinimum ? " min"
							  	  : model.getColumnSummaryMode(column) == CompoundTableModel.cSummaryModeMaximum ? " max"
								  : model.getColumnSummaryMode(column) == CompoundTableModel.cSummaryModeSum ? " sum" : " ???");
						html.append("</b> value is shown.");
						}
					if (model.getColumnRoundingMode(column) == DoubleFormat.ROUNDING_MODE_SIGNIFICANT_DIGITS)
						html.append("<br>Numerical values are rounded to ").append((int)model.getColumnRoundingValue(column)).append(" significant digits.");
					if (model.getColumnRoundingMode(column) == DoubleFormat.ROUNDING_MODE_MULTIPLE_OF)
						html.append("<br>Numerical values are rounded to multiples of ").append(model.getColumnRoundingValue(column)).append(".");
					String refColumn = model.getColumnProperty(column, CompoundTableConstants.cColumnPropertyReferencedColumn);
					if (refColumn != null) {
						String refColumnTitle = model.getColumnTitle(model.findColumn(refColumn));
						String monoOrBi = CompoundTableConstants.cColumnPropertyReferenceTypeRedundant.equals(
								model.getColumnProperty(column, CompoundTableConstants.cColumnPropertyReferenceType)) ? "Bi" : "Mono";
						html.append("<br>").append(monoOrBi).append("-directionally references '").append(refColumnTitle).append("'.");
						}

					if (model.isColumnTypeStructure(column)) {
						StringBuilder sb = new StringBuilder();
						for (int i=0; i<model.getTotalColumnCount(); i++) {
							if (model.isDescriptorColumn(i) && model.getParentColumn(i) == column) {
								if (!sb.isEmpty())
									sb.append(", ");
								sb.append(model.getColumnSpecialType(i));
								}
							}
						if (!sb.isEmpty())
							html.append("<br>Attached descriptor columns: ").append(sb);
						int coordsColumn = model.getChildColumn(column, CompoundTableConstants.cColumnType2DCoordinates);
						if (coordsColumn != -1)
							html.append("<br>Column has an attached 2D-atom-coordinate column.");

						int count = 0;
						for (int i=0; i<model.getTotalColumnCount(); i++)
							if (CompoundTableConstants.cColumnType3DCoordinates.equals(model.getColumnSpecialType(i)) && model.getParentColumn(i) == column)
								count++;
						if (count != 0)
							html.append("<br>Column has ").append(count).append(" attached 3D-atom-coordinate columns.");

						if ("true".equals(model.getColumnProperty(column, CompoundTableConstants.cColumnPropertyIsFragment)))
							html.append("<br>Column contains substructure fragments.");
						}

					html.append("</html>");
					return html.toString();
					}
				return null;
				}
			};
		}

	private void buildColumnGroupToColorMap() {
		if (mColumnGroupToColorMap == null)
			mColumnGroupToColorMap = new TreeMap<>();
		else
			mColumnGroupToColorMap.clear();

		CompoundTableModel tableModel = (CompoundTableModel)getModel();
		for (int column=0; column<tableModel.getTotalColumnCount(); column++) {
			String groups = tableModel.getColumnProperty(column, CompoundTableConstants.cColumnPropertyDisplayGroup);
			if (groups != null)
				for (String group:groups.split(";"))
					mColumnGroupToColorMap.put(group, Color.GRAY); // place holder
		}
		int colorCount = mColumnGroupToColorMap.keySet().size();
		if (colorCount != 0) {
			Color[] color = VisualizationColor.createDiverseColorList(colorCount);
			String[] groups = mColumnGroupToColorMap.keySet().toArray(new String[0]);
			for (int i=0; i<groups.length; i++)
				mColumnGroupToColorMap.put(groups[i], color[i]);
			}
		}

	public void compoundTableChanged(CompoundTableEvent e) {
		if (e.getType() == CompoundTableEvent.cNewTable) {
			mHiddenColumnMap.clear();
			}
		else if (e.getType() == CompoundTableEvent.cRemoveColumns) {
			// remove from mHiddenColumnMap all columns that cannot be found anymore
			mHiddenColumnMap.keySet().removeIf(s -> ((CompoundTableModel)getModel()).findColumn(s) == -1);

			// also remove all visible columns from columnModel, which are not in the tableModel anymore
			for (int i=getColumnModel().getColumnCount()-1; i>=0; i--) {
				TableColumn column = getColumnModel().getColumn(i);
				if (((CompoundTableModel) getModel()).findColumn((String)column.getHeaderValue()) == -1) {
					getColumnModel().removeColumn(column);
					}
				}
			if (mPreviousClickableCellColumn != -1) {
				mPreviousClickableCellColumn = e.getMapping()[mPreviousClickableCellColumn];
				if (mPreviousClickableCellColumn == -1)
					mPreviousClickableCellVisRow = -1;
				}
			}
		else if (e.getType() == CompoundTableEvent.cChangeActiveRow) {
			mCurrentRecord = ((CompoundTableModel)getModel()).getActiveRow();
			repaint();
			}
		else if (e.getType() == CompoundTableEvent.cChangeColumnDetailSource) {
			repaint();
			}
		}

	public void tableChanged(TableModelEvent e) {
		// the first call to this is by the JTable constructor, i.e. before the DETable initialization!!!

		ArrayList<DEColumnProperty> columnPropertyList = null;
		int[] rowSelection = null;

		// insertion, deletion or renaming of a column
		if (e.getFirstRow() == TableModelEvent.HEADER_ROW && e.getColumn() != TableModelEvent.ALL_COLUMNS) {
			columnPropertyList = getColumnPropertyList(e.getType() != TableModelEvent.UPDATE);
			rowSelection = getRowSelection();
			}

		super.tableChanged(e);

		// re-apply column visibility
		if (mHiddenColumnMap != null
		 && e.getFirstRow() == TableModelEvent.HEADER_ROW && e.getColumn() != TableModelEvent.ALL_COLUMNS)
			for (int column = 0; column < ((CompoundTableModel) getModel()).getTotalColumnCount(); column++)
				if (mHiddenColumnMap.containsKey(((CompoundTableModel) getModel()).getColumnTitleNoAlias(column)))
					setColumnVisibility(column, false);

		if (e.getFirstRow() == TableModelEvent.HEADER_ROW)
			updateTableRenderers(true);

		if (columnPropertyList != null)
			applyColumnProperties(columnPropertyList);

		if (e.getFirstRow() == TableModelEvent.HEADER_ROW) {
			if (e.getColumn() == TableModelEvent.ALL_COLUMNS) {
				getColumnModel().getSelectionModel().setSelectionInterval(0, getColumnModel().getColumnCount() - 1);
				}
			else {
				restoreRowSelection(rowSelection);
				((CompoundTableModel)getModel()).invalidateSelectionModel();
				}
			}
		}

	/**
	 * @param column total column index of visible or hidden column
	 * @return column width in pixel independent of UI scaling
	 */
	public int getColumnWidth(int column) {
		int viewColumn = convertTotalColumnIndexToView(column);
		if (viewColumn != -1)
			return (int)(getColumnModel().getColumn(viewColumn).getPreferredWidth()/HiDPIHelper.getUIScaleFactor());

		DEHiddenColumn hiddenColumnSpec = mHiddenColumnMap.get(((CompoundTableModel)getModel()).getColumnTitleNoAlias(column));
		return (hiddenColumnSpec == null) ? 80 : (int)(hiddenColumnSpec.columnWidth / HiDPIHelper.getUIScaleFactor());
		}

	/**
	 * @param column total column index of visible or hidden column
	 * @param width column width in pixel independent of UI scaling
	 */
	public void setColumnWidth(int column, int width) {
		int scaledWidth = (int)(width * HiDPIHelper.getUIScaleFactor());
		int viewColumn = convertTotalColumnIndexToView(column);
		if (viewColumn != -1) {
			TableColumn tc = getColumnModel().getColumn(viewColumn);
			tc.setPreferredWidth(scaledWidth);
			tc.setWidth(scaledWidth);
			}
		else {
			DEHiddenColumn hiddenColumnSpec = mHiddenColumnMap.get(((CompoundTableModel)getModel()).getColumnTitleNoAlias(column));
			if (hiddenColumnSpec != null)
				hiddenColumnSpec.columnWidth = scaledWidth;
			}
		}

	/**
	 * @param column total column index of visible or hidden column
	 * @return true, if column has a MultiLineCellRenderer set to wrap text
	 */
	public boolean isTextWrapped(int column) {
		TableCellRenderer renderer = null;
		int viewColumn = convertTotalColumnIndexToView(column);
		if (viewColumn != -1) {
			renderer = getColumnModel().getColumn(viewColumn).getCellRenderer();
			}
		else {
			DEHiddenColumn hiddenColumnSpec = mHiddenColumnMap.get(((CompoundTableModel)getModel()).getColumnTitleNoAlias(column));
			if (hiddenColumnSpec != null)
				renderer = hiddenColumnSpec.cellRenderer;
			}

		return renderer instanceof MultiLineCellRenderer && ((MultiLineCellRenderer)renderer).getLineWrap();
		}

	/**
	 * Returns true, if the column is visible despite the visibility filter would hide it;
	 * return false, if the column was explicitly declared hidden; returns null otherwise.
	 * @return null or "true" or "false"
	 */
	public String getExplicitColumnVisibilityString(int column) {
		int displayableColumn = ((CompoundTableModel)getModel()).convertToDisplayableColumnIndex(column);
		if (displayableColumn == -1)
			return null;

		int viewColumn = convertColumnIndexToView(displayableColumn);

		if (viewColumn != -1) {	// is visible
			if (!mTextFieldSearch.getText().isEmpty()
			 && !((CompoundTableModel)getModel()).getColumnTitle(column).contains(mTextFieldSearch.getText())) {
				return "true";
				}
			}
		else {
			String columnName = ((CompoundTableModel)getModel()).getColumnTitleNoAlias(column);
			DEHiddenColumn hiddenColumnSpec = mHiddenColumnMap.get(columnName);
			if (hiddenColumnSpec.isManuallyHidden)
				return "false";
			}

		return null;
		}

	public void setColumnVisibility(int column, boolean b) {
		setColumnVisibility(column, b, false);
		}

	private void setColumnVisibility(int column, boolean b, boolean isFilterAction) {
		int displayableColumn = ((CompoundTableModel)getModel()).convertToDisplayableColumnIndex(column);
		if (displayableColumn == -1)
			return;

		int viewColumn = convertColumnIndexToView(displayableColumn);
		boolean isVisible = (viewColumn != -1);
		String columnName = ((CompoundTableModel)getModel()).getColumnTitleNoAlias(column);

		if (isVisible) {
			if (b)
				return;

			TableColumn tc = getColumnModel().getColumn(viewColumn);

			// If JTable.tableChanged() has just re-created a hidden column without renderer, we keep its stored properties
			if (tc.getCellRenderer() != null || !mHiddenColumnMap.containsKey(columnName))
				mHiddenColumnMap.put(columnName, new DEHiddenColumn(tc.getCellRenderer(), tc.getPreferredWidth(),
									viewColumn, isColumnSelected(viewColumn), !isFilterAction, isFilterAction));
			removeColumn(tc);
			return;
			}

		DEHiddenColumn hiddenColumnSpec = mHiddenColumnMap.get(columnName);
		if (isFilterAction) {
			hiddenColumnSpec.isHiddenByFilter = !b;
			}
		else {
			if (b)	// if filtered out but manually selected to show, then override filter
				hiddenColumnSpec.isHiddenByFilter = false;

			hiddenColumnSpec.isManuallyHidden = !b;
			}

		if (!hiddenColumnSpec.isHiddenByFilter && !hiddenColumnSpec.isManuallyHidden) {
			int targetColumn = mIntendedColumnOrder.getColumnIndexForInsertion(column);

			addColumn(new TableColumn(displayableColumn));
			viewColumn = convertColumnIndexToView(displayableColumn);
			if (viewColumn != targetColumn) {
				mIntendedColumnOrder.setNeglectMoveColumnEvents(true);
				moveColumn(viewColumn, targetColumn);
				mIntendedColumnOrder.setNeglectMoveColumnEvents(false);
				viewColumn = targetColumn;
				}

			getColumnModel().getColumn(viewColumn).setPreferredWidth(hiddenColumnSpec.columnWidth);
			getColumnModel().getColumn(viewColumn).setCellRenderer(hiddenColumnSpec.cellRenderer);
			getColumnModel().getSelectionModel().addSelectionInterval(viewColumn, viewColumn);
			mHiddenColumnMap.remove(columnName);
			}
		}

/*	private void printHiddenStatus(String pos, boolean b, int column) {
		System.out.print(pos+": visCount:"+getColumnModel().getColumnCount()+" totalCount:"+((CompoundTableModel)getModel()).getTotalColumnCount());
		System.out.print((b?", show '":", hide '")+((CompoundTableModel)getModel()).getColumnTitle(column)+"'");
		System.out.print(", hidden:"); for (String key:mHiddenColumnMap.keySet()) System.out.print(" "+key); System.out.println();
		}*/

	private void filterColumnVisibility(String s) {
		for (int column=0; column<((CompoundTableModel)getModel()).getTotalColumnCount(); column++) {
			int displayableColumn = ((CompoundTableModel)getModel()).convertToDisplayableColumnIndex(column);
			if (displayableColumn != -1) {
				boolean isVisible = true;
				if (s != null && !s.isEmpty()) {
					String title = ((CompoundTableModel)getModel()).getColumnTitle(column);
					if (s.startsWith("regex:"))
						try { isVisible = title.matches(s.substring(6)); } catch (PatternSyntaxException pse) {}
					else if (s.indexOf(',') == -1)
						isVisible = title.contains(s);
					else {
						String[] ss = s.split(",");
						isVisible = false;
						for (String sss:ss) {
							if (title.contains(sss)) {
								isVisible = true;
								break;
								}
							}
						}
					}
				setColumnVisibility(column, isVisible, true);
				}
			}
		}

	public void setColumnFilterText(String s) {
		mTextFieldSearch.setText(s);
		filterColumnVisibility(s);
		}

	public String getColumnFilterText() {
		return mTextFieldSearch.getText();
		}

	public ArrayList<DEColumnProperty> getColumnPropertyList(boolean columnIndicesDirty) {
		CompoundTableModel tableModel = (CompoundTableModel)getModel();
		ArrayList<DEColumnProperty> columnPropertyList = new ArrayList<DEColumnProperty>();
		if (columnIndicesDirty) {
			// If INSERT or DELETE, visible column titles are kept,
			// but column order and count may change.
			for (int column=0; column<getColumnCount(); column++) {
				String visName = (String)getColumnModel().getColumn(column).getHeaderValue();
				String name = tableModel.getColumnTitleNoAlias(tableModel.findColumn(visName));
				if (name != null)
					columnPropertyList.add(new DEColumnProperty(name, getColumnModel().getColumn(column),
							getColumnModel().getSelectionModel().isSelectedIndex(column)));
				}
			}
		else {
			// If e.g. UPDATE on header, visible column title may change,
			// but column order and count is kept.
			for (int viewColumn=0; viewColumn<getColumnCount(); viewColumn++) {
				int column = convertTotalColumnIndexFromView(viewColumn);
				String name = tableModel.getColumnTitleNoAlias(column);
				columnPropertyList.add(new DEColumnProperty(name, getColumnModel().getColumn(viewColumn),
						getColumnModel().getSelectionModel().isSelectedIndex(column)));
				}
			}
		return columnPropertyList;
		}

	/**
	 * Using a DEColumnOrderHelper, this class tracks the desired order of displayable columns.
	 * If a hidden column is shown, then it should appear, where is was before hiding it.
	 * If visible columns were repositioned in-between, then the DEColumnOrderHelper does its
	 * best to find a suitable position.
	 * This method returnes a TAB-delimited list of all displayable columns in the desired
	 * display order. If this order exactly matches the order of the native column order in
	 * the underlying CompoundTableModel, the null is returned.
	 * @return TAB delimited String of visible column names or null if in native order
	 */
	public String getColumnOrderString() {
		if (mIntendedColumnOrder.isNative())
			return null;

		CompoundTableModel tableModel = (CompoundTableModel)getModel();
		StringBuilder buf = new StringBuilder();
		for (int column: mIntendedColumnOrder) {
			if (!buf.isEmpty())
				buf.append('\t');
			buf.append(tableModel.getColumnTitleNoAlias(column));
			}

		return buf.toString();

/*		int previousColumn = -1;
		boolean inNativeOrder = true;
		for (int viewColumn=0; viewColumn<getColumnCount(); viewColumn++) {
			int column = convertTotalColumnIndexFromView(viewColumn);
			if (column < previousColumn) {
				inNativeOrder = false;
				break;
				}
			previousColumn = column;
			}
		if (inNativeOrder)
			return null;

		CompoundTableModel tableModel = (CompoundTableModel)getModel();
		StringBuffer buf = new StringBuffer();
		for (int viewColumn=0; viewColumn<getColumnCount(); viewColumn++) {
			int column = convertTotalColumnIndexFromView(viewColumn);
			if (buf.length() != 0)
				buf.append('\t');
			buf.append(tableModel.getColumnTitleNoAlias(column));
			}
		return buf.toString();  */
		}

	public DEColumnOrder getIntendedColumnOrder() {
		return mIntendedColumnOrder;
		}

	/**
	 * Rearranges visible columns to match given column order.
	 * @param columnOrder TAB delimited String of column names
	 */
	public void setColumnOrderString(String columnOrder) {
		setColumnOrder(columnOrder.split("\\t"));
		}

	private void setColumnOrder(String[] columnTitle) {
		mIntendedColumnOrder.setNeglectMoveColumnEvents(true);

		CompoundTableModel tableModel = (CompoundTableModel)getModel();
		int dispIndex = 0;
		int visIndex = 0;
		for (String title:columnTitle) {
			if (dispIndex >= mIntendedColumnOrder.size())   // just in case a column is multiple times in the list (happened already)
				break;

			int column = tableModel.findColumn(title);
			if (column != -1) {
				int displayableColumn = tableModel.convertToDisplayableColumnIndex(column);
				if (displayableColumn != -1) {
					Integer object = column;
					mIntendedColumnOrder.remove(object);
					mIntendedColumnOrder.add(dispIndex++, object);

					int viewColumn = convertColumnIndexToView(displayableColumn);
					if (viewColumn != -1)
						getColumnModel().moveColumn(viewColumn, visIndex++);
					}
				}
			}

		mIntendedColumnOrder.setNeglectMoveColumnEvents(false);
		}

	/**
	 * Restores column order and column widths from a columnPropertyList.
	 * @param columnPropertyList
	 */
	private void applyColumnProperties(ArrayList<DEColumnProperty> columnPropertyList) {
		for (DEColumnProperty columnProperty:columnPropertyList)
			columnProperty.apply(this);

		String[] columnTitle = new String[columnPropertyList.size()];
		for (int i=0; i<columnPropertyList.size(); i++)
			columnTitle[i] = columnPropertyList.get(i).getColumnName();
		setColumnOrder(columnTitle);
		}

	/**
	 * Converts from CompoundTableModel's total column index to JTable's view column index.
	 * If the column is not displayable or if it is set to hidden in the view -1 is returned.
	 * @param column total column index
	 * @return view column index or -1, if view doesn't display that column
	 */
	public int convertTotalColumnIndexToView(int column) {
		int modelColumn = ((CompoundTableModel)getModel()).convertToDisplayableColumnIndex(column);
		return (modelColumn == -1) ? -1 : convertColumnIndexToView(modelColumn);
		}

	/**
	 * Converts from JTable's view column index to CompoundTableModel's total column index.
	 * @param viewColumn view column index
	 * @return total column index
	 */
	public int convertTotalColumnIndexFromView(int viewColumn) {
		return (viewColumn == -1) ? -1
			 : ((CompoundTableModel)getModel()).convertFromDisplayableColumnIndex(convertColumnIndexToModel(viewColumn));
		}

	public void rowNumberClicked(int row) {
		mCurrentRecord = ((CompoundTableModel)getModel()).getRecord(row);
		((CompoundTableModel)getModel()).setActiveRow(mCurrentRecord);
		repaint();
		}

	private int[] getRowSelection() {
		CompoundTableModel tableModel = (CompoundTableModel)getModel();
		int rowCount = tableModel.getTotalRowCount();
		int[] selection = new int[(rowCount+31)/32];
		for (int row=0; row<rowCount; row++)
			if (tableModel.getTotalRecord(row).isSelected())
				selection[row >> 5] |= (1 << (row % 32));
		return selection;
		}

	private void restoreRowSelection(int[] selection) {
		CompoundTableModel tableModel = (CompoundTableModel)getModel();
		int rowCount = tableModel.getTotalRowCount();
		for (int row=0; row<rowCount; row++)
			if ((selection[row >> 5] & (1 << (row % 32))) != 0)
				tableModel.getTotalRecord(row).setSelection(true);
		}
	}

class DEHiddenColumn {
	boolean isManuallyHidden,isHiddenByFilter;
	TableCellRenderer cellRenderer;
	int columnWidth, viewIndex;
	boolean isSelected;

	public DEHiddenColumn(TableCellRenderer cellRenderer, int columnWidth, int viewIndex, boolean isSelected, boolean isManuallyHidden, boolean isHiddenByFilter) {
		this.cellRenderer = cellRenderer;
		this.columnWidth = columnWidth;
		this.viewIndex = viewIndex;
		this.isSelected = isSelected;
		this.isManuallyHidden = isManuallyHidden;
		this.isHiddenByFilter = isHiddenByFilter;
		}
	}

class DEColumnProperty {
	private final String columnName;
	TableCellRenderer cellRenderer;
	int width;
	boolean isSelected;

	public DEColumnProperty(String columnName, TableColumn column, boolean isSelected) {
		this.columnName = columnName;
		cellRenderer = column.getCellRenderer();
		width = column.getPreferredWidth();
		this.isSelected = isSelected;
		}

	public String getColumnName() {
		return columnName;
		}

	public void apply(DETable table) {
		int column = ((CompoundTableModel)table.getModel()).findColumn(columnName);
		int viewColumn = table.convertTotalColumnIndexToView(column);
		if (viewColumn != -1) {
			TableColumn tableColumn = table.getColumnModel().getColumn(viewColumn);
			tableColumn.setCellRenderer(cellRenderer);
			tableColumn.setPreferredWidth(width);
			table.getColumnModel().getSelectionModel().addSelectionInterval(viewColumn, viewColumn);
			}
		}
	}
