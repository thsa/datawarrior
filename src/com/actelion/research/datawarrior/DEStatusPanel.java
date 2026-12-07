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

import com.actelion.research.calc.ProgressListener;
import com.actelion.research.gui.JProgressPanel;
import com.actelion.research.gui.hidpi.HiDPIHelper;
import com.actelion.research.table.model.CompoundListSelectionModel;
import com.actelion.research.table.model.CompoundRecord;
import com.actelion.research.table.model.CompoundTableModel;
import com.actelion.research.util.ColorHelper;
import com.actelion.research.util.DoubleFormat;
import info.clearthought.layout.TableLayout;

import javax.swing.*;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;
import java.awt.*;
import java.util.Arrays;

/**
 * Title:		DEStatusPanel.java
 * Description: Status panel with progress bar and message area for data explorer
 * Copyright:	Copyright (c) 2001
 * Company:     Actelion Ltd.
 * @author      Thomas Sander
 * @version     1.0
 */

public class DEStatusPanel extends JPanel
		implements ListSelectionListener,ProgressListener {
	private static final long serialVersionUID = 0x20060904;

	private static final int SHOW_ERROR = 1;
	private static final int START_PROGRESS = 2;
	private static final int UPDATE_PROGRESS = 3;
	private static final int STOP_PROGRESS = 4;
	private static final int MAX_STATISTICS_CELLS = 200000;

	private final DEFrame mParentFrame;
	private final CompoundTableModel mTableModel;
	private final JProgressBar mProgressBar = new JProgressBar();
	private final JLabel mMemoryLabel = new JLabel();
	private final JLabel mCellStatisticsLabel = new JLabel();
	private final JPanel mMemoryAndStatisticsPanel;
	private final JLabel mRowsLabel = new JLabel();
	private final JLabel mProgressLabel = new JLabel();
	private final JProgressPanel mMacroProgressPanel = new JProgressPanel(true);
	private int mTotalRows, mVisibleRows, mSelectedRows;
	private StringBuilder mLabelBuffer;
	private String mKeyColorTag,mValueColorTag;
	private volatile float mUpdateFactor;
	private volatile boolean mUpdateActionPending;
	private volatile int mUpdateStatus;
	private volatile boolean mProgressVisible;

	public DEStatusPanel(DEFrame parent, CompoundTableModel tableModel) {
		mParentFrame = parent;
		mTableModel = tableModel;
		mTableModel.addProgressListener(this);

		Font labelFont = UIManager.getFont("Label.font");
		Font font = labelFont.deriveFont(Font.BOLD, labelFont.getSize()*12/13);


		mMemoryLabel.setFont(font);
		mCellStatisticsLabel.setFont(font);
		mProgressLabel.setFont(font);
		mRowsLabel.setFont(font);

		Dimension pbSize = new Dimension(HiDPIHelper.scale(80), HiDPIHelper.scale(10));
		mProgressBar.setVisible(false);
		mProgressBar.setPreferredSize(pbSize);
		mProgressBar.setMaximumSize(pbSize);
		mProgressBar.setMinimumSize(pbSize);
		mProgressBar.setSize(pbSize);

		startMemoryLabelTimer();

		int w = HiDPIHelper.scale(68);
		int gap = HiDPIHelper.scale(8);
		double[][] size = { {gap, TableLayout.PREFERRED, gap, TableLayout.FILL, gap, TableLayout.PREFERRED, gap, TableLayout.PREFERRED},
							{gap>>1, TableLayout.FILL, TableLayout.PREFERRED, TableLayout.FILL, gap>>2} };

		// memory label and statistics of selected table cells share the space left of the row counts
		mMemoryAndStatisticsPanel = new JPanel(new BorderLayout(HiDPIHelper.scale(12), 0));
		mMemoryAndStatisticsPanel.setOpaque(false);
		mMemoryAndStatisticsPanel.add(mMemoryLabel, BorderLayout.WEST);
		mMemoryAndStatisticsPanel.add(mCellStatisticsLabel, BorderLayout.CENTER);

		setLayout(new TableLayout(size));
		add(mMemoryAndStatisticsPanel, "1,1,3,3");
		add(mRowsLabel, "5,1,5,3");
		add(mMacroProgressPanel, "7,1,7,3");
		}

	private void updateMemoryLabel() {
		long total = Runtime.getRuntime().totalMemory();
		long max = Runtime.getRuntime().maxMemory();
		long used = total - Runtime.getRuntime().freeMemory();
		mMemoryLabel.setText(toMegabyte(used).concat(" of ").concat(toMegabyte(total).concat(" MB")));
		}

	private void startMemoryLabelTimer() {
		new Timer(5000, l -> updateMemoryLabel() ).start();
		}

	private String toMegabyte(long l) {
		return Long.toString((l + 524288L) / 1048574L);
		}

	/**
	 * Calculates count, sum, mean, median, standard deviation and range of the numerical values
	 * of the selected table cells, i.e. of selected columns in selected rows. Values of logarithmic
	 * columns are converted back to their original values.
	 * @return status text and tooltip or null, if no cells are selected
	 */
	public void updateCellStatistics() {
		DETable table = mParentFrame.getMainFrame().getMainPane().getTable();
		if (table == null) {
			mCellStatisticsLabel.setText("");
			mCellStatisticsLabel.setToolTipText(null);
			return;
			}

		int[] viewRow = table.getSelectedRows();
		int[] viewColumn = table.getSelectedColumns();
		if (viewRow.length == 0 || viewColumn.length == 0) {
			mCellStatisticsLabel.setText("");
			mCellStatisticsLabel.setToolTipText(null);
			return;
			}

		initializeLabelText();

		long cellCount = (long)viewRow.length * viewColumn.length;
		if (cellCount > MAX_STATISTICS_CELLS) {
			addLabelEntry("Cells:", Long.toString(cellCount));
			mCellStatisticsLabel.setText(finalizeLabelText());
			mCellStatisticsLabel.setToolTipText("Too many selected cells for statistics.");
			return;
			}

		double[] value = new double[(int)cellCount];
		int count = 0;
		for (int row:viewRow) {
			if (row < mTableModel.getRowCount()) {
				CompoundRecord record = mTableModel.getRecord(row);
				for (int vc:viewColumn) {
					int column = table.convertTotalColumnIndexFromView(vc);
					if (mTableModel.isColumnTypeDouble(column) && !mTableModel.isColumnTypeDate(column)) {
						double v = record.getDouble(column);
						if (!Double.isNaN(v))
							value[count++] = mTableModel.isLogarithmicViewMode(column) ? Math.pow(10, v) : v;
					}
				}
			}
		}

		if (count == 0) {
			addLabelEntry("Cells:", Long.toString(cellCount));
			mCellStatisticsLabel.setText(finalizeLabelText());
			mCellStatisticsLabel.setToolTipText("None of the selected cells have numerical content.");
			return;
		}

		Arrays.sort(value, 0, count);
		double sum = 0.0;
		for (int i=0; i<count; i++)
			sum += value[i];
		double mean = sum / count;
		double median = (count % 2 == 1) ? value[count/2] : (value[count/2-1] + value[count/2]) / 2.0;
		double squareSum = 0.0;
		for (int i=0; i<count; i++)
			squareSum += (value[i] - mean) * (value[i] - mean);

		addLabelEntry("Cells:", Long.toString(cellCount) + (count == cellCount ? "" : " ("+count+" numerical)"));
		addLabelEntry("Sum:", DoubleFormat.toString(sum, 5));
		addLabelEntry("Mean:", DoubleFormat.toString(mean, 5));
		addLabelEntry("Median:", DoubleFormat.toString(median, 5));
		if (count > 1)
			addLabelEntry("SD:", DoubleFormat.toString(Math.sqrt(squareSum / (count-1)), 5));
		addLabelEntry("Range:", DoubleFormat.toString(value[0], 5)+" to "+DoubleFormat.toString(value[count-1], 5));
		String tooltip = "<html>Statistics of the "+count+" numerical value(s) of the selected cells:<br>"
				+ "SD is the sample standard deviation. Logarithmic columns contribute their original values.</html>";
		mCellStatisticsLabel.setText(finalizeLabelText());
		mCellStatisticsLabel.setToolTipText(tooltip);
	}

	private void setProgressVisible(boolean b) {
		if (mProgressVisible != b) {
			if (b) {
				remove(mMemoryAndStatisticsPanel);
				add(mProgressBar, "1,2");
				add(mProgressLabel, "3,1,3,3");
				}
			else {
				add(mMemoryAndStatisticsPanel, "1,1,3,3");
				remove(mProgressBar);
				remove(mProgressLabel);
				}
			mProgressVisible = b;
			validate();
			}
		}

	public JProgressPanel getMacroProgressPanel() {
		return mMacroProgressPanel;
		}

	public void setNoOfRecords(int no) {
		if (no != mTotalRows) {
			mTotalRows = no;
			updateRowsLabel();
			}
		}

	public void setNoOfVisible(int no) {
		if (no != mVisibleRows) {
			mVisibleRows = no;
			updateRowsLabel();
			}
		}

	private void setNoOfSelected(int no) {
		if (no != mSelectedRows) {
			mSelectedRows = no;
			updateRowsLabel();
			}
		}

	private void updateRowsLabel() {
		initializeLabelText();
		addLabelEntry("Total:", Integer.toString(mTotalRows));
		addLabelEntry("Visible:", Integer.toString(mVisibleRows));
		addLabelEntry("Selected:", Integer.toString(mSelectedRows));
		mRowsLabel.setText(finalizeLabelText());
		}

	private void initializeLabelText() {
		mLabelBuffer = new StringBuilder("<html><nobr>");
		Color valueColor = mRowsLabel.getForeground();
		Color keyColor = ColorHelper.perceivedBrightness(valueColor) > 0.5 ? valueColor.darker() : valueColor.brighter();
		mKeyColorTag = "<font color='#" + Integer.toHexString(keyColor.getRGB() & 0x00ffffff)+"'>";
		mValueColorTag = "<font color='#" + Integer.toHexString(valueColor.getRGB() & 0x00ffffff)+"'>";
		}

	private void addLabelEntry(String key, String value) {
		if (mLabelBuffer.length() > 12)
			mLabelBuffer.append("&nbsp;&nbsp;&nbsp;");
		mLabelBuffer.append(mKeyColorTag);
		mLabelBuffer.append(key);
		mLabelBuffer.append("</font>");
		mLabelBuffer.append(mValueColorTag);
		mLabelBuffer.append(value);
		mLabelBuffer.append("</font>");
		}

	private String finalizeLabelText() {
		mLabelBuffer.append("</nobr></html>");
		return mLabelBuffer.toString();
		}

	public void setRecording(boolean isRecording) {
		mMacroProgressPanel.showMessage(isRecording ? "Recording..." : "");
		}

	public void startProgress(String text, int min, int max) {
		doActionThreadSafe(START_PROGRESS, text, min, max);
		}

	public void valueChanged(ListSelectionEvent e) {
		if (!e.getValueIsAdjusting()) {
			setNoOfSelected(((CompoundListSelectionModel)e.getSource()).getSelectionCount());
			}
		}

	public void updateProgress(int value) {
		doActionThreadSafe(UPDATE_PROGRESS, null, value, 0);
		}

	public void updateProgress(int value, String message) {
		doActionThreadSafe(UPDATE_PROGRESS, message, value, 0);
		}

	public void stopProgress() {
		doActionThreadSafe(STOP_PROGRESS, null, 0, 0);
		}

	public void showErrorMessage(final String message) {
		doActionThreadSafe(SHOW_ERROR, message, 0, 0);
		}

	private void doActionThreadSafe(final int action, final String text, final int v1, final int v2) {
		if (action == START_PROGRESS) {
			mUpdateFactor = (v2 - v1 <= 10000) ? 1.0f : 10000.0f / (v2 - v1);
			mUpdateStatus = v1;
			}
		if (action == UPDATE_PROGRESS)
			mUpdateStatus = (v1 >= 0) ? v1 : mUpdateStatus - v1;

		if (SwingUtilities.isEventDispatchThread()) {
			doAction(action, text, v1, v2);
			}
		else {
			if (action == UPDATE_PROGRESS) {
				if (!mUpdateActionPending) {
					mUpdateActionPending = true;
					try {
						SwingUtilities.invokeLater(() -> {
							doAction(action, text, v1, v2);
							mUpdateActionPending = false;
							} );
						}
					catch (Exception e) {}
					}
				}
			else {
				try {
					SwingUtilities.invokeLater(() -> doAction(action, text, v1, v2) );
					}
				catch (Exception e) {}
				}
			}
		}

	private void doAction(final int action, final String text, final int v1, final int v2) {
		switch (action) {
		case SHOW_ERROR:
			Component c = this;
			while (!(c instanceof Frame))
				c = c.getParent();
			JOptionPane.showMessageDialog(c, text);
			break;
		case START_PROGRESS:
			mProgressBar.setVisible(true);
			mProgressBar.setMinimum(Math.round(mUpdateFactor*v1));
			mProgressBar.setMaximum(Math.round(mUpdateFactor*v2));
			mProgressBar.setValue(Math.round(mUpdateFactor*v1));
			mProgressLabel.setText(text);
			setProgressVisible(true);
			break;
		case UPDATE_PROGRESS:
			mProgressBar.setValue(Math.round(mUpdateFactor*mUpdateStatus));
			if (text != null)
				mProgressLabel.setText(text);
			break;
		case STOP_PROGRESS:
			mProgressLabel.setText("");
			mProgressBar.setValue(mProgressBar.getMinimum());
			mProgressBar.setVisible(false);
			setProgressVisible(false);
			break;
			}
		}
	}
