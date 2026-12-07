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

package com.actelion.research.datawarrior.task.data;

import com.actelion.research.datawarrior.task.AbstractMultiColumnTask;
import com.actelion.research.gui.hidpi.HiDPIHelper;
import com.actelion.research.table.model.CompoundTableModel;
import info.clearthought.layout.TableLayout;

import javax.swing.*;
import java.awt.*;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Removes repeated entries and/or empty entries within multi-entry cells of the chosen columns,
 * e.g. 'A; B; A; C' becomes 'A; B; C'. The first occurrence of an entry is kept, the order of entries
 * and the separators used in the cell are not changed. No rows are removed. Cells, which don't contain
 * anything to remove, are not touched.
 */
public class DETaskPruneMultipleValueCells extends AbstractMultiColumnTask {
	public static final String TASK_NAME = "Prune Multiple Value Cells";

	private static final String PROPERTY_REMOVE_DUPLICATES = "removeDuplicates";
	private static final String PROPERTY_REMOVE_EMPTY = "removeEmpty";

	// the same separators as used by CompoundTableModel.separateEntries()
	private static final Pattern SEPARATOR_PATTERN = Pattern.compile(" *\n *| *; *");

	private static final int PROGRESS_STEPS_PER_COLUMN = 100;

	private JCheckBox mCheckBoxRemoveDuplicates,mCheckBoxRemoveEmpty;

	public DETaskPruneMultipleValueCells(Frame owner, CompoundTableModel tableModel) {
		super(owner, tableModel, true);
		}

	@Override
	public String getTaskName() {
		return TASK_NAME;
		}

	@Override
	public JPanel createInnerDialogContent() {
		int gap = HiDPIHelper.scale(8);
		double[][] size = { {TableLayout.PREFERRED}, {TableLayout.PREFERRED, gap>>1, TableLayout.PREFERRED, gap} };
		JPanel panel = new JPanel();
		panel.setLayout(new TableLayout(size));
		mCheckBoxRemoveDuplicates = new JCheckBox("Remove duplicate entries");
		mCheckBoxRemoveEmpty = new JCheckBox("Remove empty entries");
		panel.add(mCheckBoxRemoveDuplicates, "0,0");
		panel.add(mCheckBoxRemoveEmpty, "0,2");
		return panel;
		}

	@Override
	public Properties getDialogConfiguration() {
		Properties configuration = super.getDialogConfiguration();
		configuration.setProperty(PROPERTY_REMOVE_DUPLICATES, mCheckBoxRemoveDuplicates.isSelected() ? "true" : "false");
		configuration.setProperty(PROPERTY_REMOVE_EMPTY, mCheckBoxRemoveEmpty.isSelected() ? "true" : "false");
		return configuration;
		}

	@Override
	public void setDialogConfiguration(Properties configuration) {
		super.setDialogConfiguration(configuration);
		mCheckBoxRemoveDuplicates.setSelected(!"false".equals(configuration.getProperty(PROPERTY_REMOVE_DUPLICATES)));
		mCheckBoxRemoveEmpty.setSelected(!"false".equals(configuration.getProperty(PROPERTY_REMOVE_EMPTY)));
		}

	@Override
	public void setDialogConfigurationToDefault() {
		super.setDialogConfigurationToDefault();
		mCheckBoxRemoveDuplicates.setSelected(true);
		mCheckBoxRemoveEmpty.setSelected(true);
		}

	@Override
	public boolean isConfigurationValid(Properties configuration, boolean isLive) {
		if (!super.isConfigurationValid(configuration, isLive))
			return false;
		if ("false".equals(configuration.getProperty(PROPERTY_REMOVE_DUPLICATES))
		 && "false".equals(configuration.getProperty(PROPERTY_REMOVE_EMPTY))) {
			showErrorMessage("Neither duplicate nor empty entries are to be removed.");
			return false;
			}
		return true;
		}

	@Override
	public boolean isCompatibleColumn(int column) {
		return getTableModel().isColumnDisplayable(column)
			&& getTableModel().getColumnSpecialType(column) == null;
		}

	@Override
	public void runTask(Properties configuration) {
		CompoundTableModel tableModel = getTableModel();
		int[] columnList = getColumnList(configuration);
		boolean removeDuplicates = !"false".equals(configuration.getProperty(PROPERTY_REMOVE_DUPLICATES));
		boolean removeEmpty = !"false".equals(configuration.getProperty(PROPERTY_REMOVE_EMPTY));
		int rowCount = tableModel.getTotalRowCount();
		int checkInterval = Math.max(1, rowCount / PROGRESS_STEPS_PER_COLUMN);

		int cellCount = 0;
		startProgress("Removing entries...", 0, columnList.length * PROGRESS_STEPS_PER_COLUMN);
		for (int i=0; i<columnList.length && !threadMustDie(); i++) {
			int column = columnList[i];
			boolean columnChanged = false;
			for (int row=0; row<rowCount; row++) {
				if (row % checkInterval == 0) {
					if (threadMustDie())
						break;
					updateProgress(i * PROGRESS_STEPS_PER_COLUMN + (int)((long)row * PROGRESS_STEPS_PER_COLUMN / rowCount));
					}

				String value = tableModel.getTotalValueAt(row, column);
				if (value == null || value.isEmpty())
					continue;

				String[] entry = tableModel.separateEntries(value);
				if (entry.length < 2)
					continue;

				String newValue = removeEntries(value, entry, removeDuplicates, removeEmpty);
				if (newValue != null) {
					tableModel.setTotalValueAt(newValue, row, column);
					columnChanged = true;
					cellCount++;
					}
				}

			if (columnChanged)
				tableModel.finalizeChangeAlphaNumericalColumn(column, 0, rowCount);
			}

		if (isInteractive())
			showMessage((cellCount == 0) ? "No cell needed to be changed." : cellCount+" cell(s) were changed.", INFORMATION_MESSAGE);
		}

	/**
	 * Rebuilds a cell value without repeated and/or empty entries keeping the first occurrence
	 * of every entry, the order of entries and the separators between them.
	 * @param value the cell content
	 * @param entry the entries as returned by separateEntries(value)
	 * @param removeDuplicates
	 * @param removeEmpty
	 * @return the new cell value or null, if nothing would change
	 */
	private String removeEntries(String value, String[] entry, boolean removeDuplicates, boolean removeEmpty) {
		ArrayList<String> part = new ArrayList<>();
		ArrayList<String> separator = new ArrayList<>();
		Matcher matcher = SEPARATOR_PATTERN.matcher(value);
		int position = 0;
		while (matcher.find()) {
			part.add(value.substring(position, matcher.start()));
			separator.add(matcher.group());
			position = matcher.end();
			}
		part.add(value.substring(position));

		// don't touch a cell, if our separation differs from the table model's one
		if (part.size() != entry.length)
			return null;
		for (int i=0; i<entry.length; i++)
			if (!part.get(i).equals(entry[i]))
				return null;

		HashSet<String> foundEntries = new HashSet<>();
		StringBuilder sb = new StringBuilder();
		int count = 0;
		for (int i=0; i<entry.length; i++) {
			if (entry[i].isEmpty() && removeEmpty)
				continue;
			if (!foundEntries.add(entry[i]) && removeDuplicates)
				continue;
			if (count++ != 0)
				sb.append(separator.get(i-1));
			sb.append(entry[i]);
			}

		String newValue = sb.toString();
		return newValue.equals(value) ? null : newValue;
		}
	}
