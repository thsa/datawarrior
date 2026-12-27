/*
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
 */

package com.actelion.research.datawarrior;

import com.actelion.research.datawarrior.task.AbstractViewTask;
import com.actelion.research.datawarrior.task.DEMacroRecorder;
import com.actelion.research.datawarrior.task.table.DETaskSetNumericalColumnDisplayMode;
import com.actelion.research.datawarrior.task.table.DETaskSetTextBackgroundColor;
import com.actelion.research.datawarrior.task.table.DETaskSetTextColor;
import com.actelion.research.datawarrior.task.table.DETaskSetTextWrapping;
import com.actelion.research.table.CompoundTableColorHandler;
import com.actelion.research.table.model.CompoundTableModel;

import java.util.ArrayList;
import java.util.Properties;

/**
 * Copies the format of one table column and pastes it onto other columns, also in another window:
 * text color, background color, rounding, the display of multiple values per cell (numerical columns),
 * text wrapping and column width. Name, alias, description and data type are not part of the format.
 * Colors are applied by the existing color tasks, which are recorded in the macro recorder. If the source
 * column is colored by its own values, then a target column is colored by the target's own values.
 */
public class DEColumnFormat {
	// configuration keys of DETaskAbstractSetTableColor and DETaskAbstractSetColor
	private static final String PROPERTY_COLUMN = "column";
	private static final String PROPERTY_COLOR_BY = "colorBy";

	private static DEColumnFormat sCopiedFormat;

	private final String mSourceColumnName;
	private Properties mTextColor,mBackgroundColor;
	private boolean mIsTextColorByItself,mIsBackgroundColorByItself,mIsNumerical,mIsTextColumn,mIsWrapped;
	private int mRoundingMode,mSummaryMode;
	private double mRoundingValue;
	private boolean mIsCountHidden,mIsStdDeviationShown,mIsModifierExcluded;
	private final int mColumnWidth,mAlignment;

	/**
	 * Remembers the format of the given column for later pasting.
	 * @param mainPane
	 * @param tableView
	 * @param column total column index
	 */
	public static void copy(DEMainPane mainPane, DETableView tableView, int column) {
		sCopiedFormat = new DEColumnFormat(mainPane, tableView, column);
		}

	public static boolean hasCopy() {
		return sCopiedFormat != null;
		}

	/**
	 * Applies the copied format to the given columns.
	 * @param frame
	 * @param mainPane
	 * @param tableView
	 * @param columnList total column indexes
	 */
	public static void paste(DEFrame frame, DEMainPane mainPane, DETableView tableView, int[] columnList) {
		if (sCopiedFormat != null && columnList != null && columnList.length != 0)
			sCopiedFormat.apply(frame, mainPane, tableView, columnList);
		}

	private DEColumnFormat(DEMainPane mainPane, DETableView tableView, int column) {
		CompoundTableModel tableModel = tableView.getTableModel();
		CompoundTableColorHandler colorHandler = tableView.getColorHandler();
		mSourceColumnName = tableModel.getColumnTitleNoAlias(column);

		if (colorHandler.hasColorAssigned(column, CompoundTableColorHandler.FOREGROUND)) {
			mTextColor = new Properties();
			new DETaskSetTextColor(null, mainPane, tableView, column).addViewConfiguration(tableView, mTextColor);
			mIsTextColorByItself = mSourceColumnName.equals(mTextColor.getProperty(PROPERTY_COLOR_BY));
			}
		if (colorHandler.hasColorAssigned(column, CompoundTableColorHandler.BACKGROUND)) {
			mBackgroundColor = new Properties();
			new DETaskSetTextBackgroundColor(null, mainPane, tableView, column).addViewConfiguration(tableView, mBackgroundColor);
			mIsBackgroundColorByItself = mSourceColumnName.equals(mBackgroundColor.getProperty(PROPERTY_COLOR_BY));
			}

		mIsNumerical = tableModel.isColumnTypeDouble(column);
		if (mIsNumerical) {
			mRoundingMode = tableModel.getColumnRoundingMode(column);
			mRoundingValue = tableModel.getColumnRoundingValue(column);
			mSummaryMode = tableModel.getColumnSummaryMode(column);
			mIsCountHidden = tableModel.isColumnSummaryCountHidden(column);
			mIsStdDeviationShown = tableModel.isColumnStdDeviationShown(column);
			mIsModifierExcluded = tableModel.getColumnModifierExclusion(column);
			}

		mIsTextColumn = (tableModel.getColumnSpecialType(column) == null);
		mIsWrapped = mIsTextColumn && tableView.getTable().isTextWrapped(column);
		mColumnWidth = tableView.getTable().getColumnWidth(column);
		mAlignment = tableView.getTextAlignment(column);
		}

	private void apply(DEFrame frame, DEMainPane mainPane, DETableView tableView, int[] columnList) {
		CompoundTableModel tableModel = tableView.getTableModel();

		ArrayList<Integer> numericalList = new ArrayList<>();
		ArrayList<Integer> wrapList = new ArrayList<>();
		for (int column:columnList) {
			String columnName = tableModel.getColumnTitleNoAlias(column);
			if (mTextColor != null)
				applyColor(new DETaskSetTextColor(frame, mainPane, tableView, column) {
					@Override public void showErrorMessage(String msg) {}	// we need to suppress the message in case column types are not compatible with color options
				}, mTextColor, columnName, mIsTextColorByItself);
			if (mBackgroundColor != null)
				applyColor(new DETaskSetTextBackgroundColor(frame, mainPane, tableView, column) {
					@Override public void showErrorMessage(String msg) {}	// we need to suppress the message in case column types are not compatible with color options
				}, mBackgroundColor, columnName, mIsBackgroundColorByItself);
			if (tableModel.isColumnTypeDouble(column))
				numericalList.add(column);
			if (mIsTextColumn && tableModel.getColumnSpecialType(column) == null && tableView.isColumnVisible(column))
				wrapList.add(column);
			tableView.getTable().setColumnWidth(column, mColumnWidth);
			if (mIsTextColumn && tableModel.getColumnSpecialType(column) == null && tableView.isColumnVisible(column))
				tableView.setTextAlignment(column, mAlignment);
			}

		if (mIsNumerical && !numericalList.isEmpty())
			new DETaskSetNumericalColumnDisplayMode(frame, tableModel, toArray(numericalList), mSummaryMode, mIsCountHidden ? 1 : 0,
					mIsStdDeviationShown ? 0 : 1, mRoundingMode, mRoundingValue, mIsModifierExcluded ? 1 : 0).defineAndRun();

		if (!wrapList.isEmpty())
			new DETaskSetTextWrapping(frame, tableView, toArray(wrapList), mIsWrapped).defineAndRun();

		tableView.getTable().getTableHeader().repaint();
		tableView.getTable().repaint();
		}

	private void applyColor(AbstractViewTask task, Properties sourceConfiguration, String columnName, boolean isColoredByItself) {
		Properties configuration = (Properties)sourceConfiguration.clone();
		configuration.setProperty(PROPERTY_COLUMN, columnName);
		if (isColoredByItself)
			configuration.setProperty(PROPERTY_COLOR_BY, columnName);
		task.setConfiguredView(configuration);
		DEMacroRecorder.record(task, configuration);
		task.executeAsSubtask(configuration, null);
		}

	private static int[] toArray(ArrayList<Integer> list) {
		int[] array = new int[list.size()];
		for (int i=0; i<array.length; i++)
			array[i] = list.get(i);
		return array;
		}
	}
