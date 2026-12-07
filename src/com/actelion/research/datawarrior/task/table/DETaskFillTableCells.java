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

package com.actelion.research.datawarrior.task.table;

import com.actelion.research.chem.Canonizer;
import com.actelion.research.chem.IDCodeParserWithoutCoordinateInvention;
import com.actelion.research.chem.StereoMolecule;
import com.actelion.research.chem.io.CompoundTableConstants;
import com.actelion.research.chem.name.StructureNameResolver;
import com.actelion.research.datawarrior.DETable;
import com.actelion.research.datawarrior.task.ConfigurableTask;
import com.actelion.research.gui.hidpi.HiDPIHelper;
import com.actelion.research.table.model.CompoundRecord;
import com.actelion.research.table.model.CompoundTableModel;
import info.clearthought.layout.TableLayout;

import javax.swing.*;
import java.awt.*;
import java.awt.datatransfer.DataFlavor;
import java.util.ArrayList;
import java.util.Properties;

/**
 * Writes one value into all selected table cells, i.e. into all selected columns of all selected visible rows.
 * Alphanumerical columns take the value as it is. A structure column takes it, if it is a valid idcode
 * (optionally followed by a space and encoded coordinates): the coordinates go into the column's coordinate
 * child column and all other child columns are cleared to be recalculated. Other special columns are skipped.
 */
public class DETaskFillTableCells extends ConfigurableTask {
	public static final String TASK_NAME = "Fill Table Cells";

	private static final String PROPERTY_VALUE = "value";

	private DETable mTable;
	private CompoundTableModel mTableModel;
	private JTextField mTextFieldValue;
	private String mValue;

	/**
	 * Constructor for showing the dialog to enter the value, which is initialized from the clipboard.
	 * @param owner
	 * @param tableModel
	 * @param table
	 */
	public DETaskFillTableCells(Frame owner, CompoundTableModel tableModel, DETable table) {
		this(owner, tableModel, table, null);
	}

	/**
	 * @param owner
	 * @param tableModel
	 * @param table
	 * @param value if not null, then the task runs with this value without showing a dialog
	 */
	public DETaskFillTableCells(Frame owner, CompoundTableModel tableModel, DETable table, String value) {
		super(owner, false);
		mTableModel = tableModel;
		mTable = table;
		mValue = value;
	}

	@Override
	public String getTaskName() {
		return TASK_NAME;
	}

	@Override
	public Properties getPredefinedConfiguration() {
		Properties configuration = null;

		if (mValue != null) {
			configuration = new Properties();
			configuration.setProperty(PROPERTY_VALUE, mValue);
		}

		return configuration;
	}

	@Override
	public JComponent createDialogContent() {
		int gap = HiDPIHelper.scale(8);
		double[][] size = { {gap, TableLayout.PREFERRED, gap, TableLayout.PREFERRED, gap},
							{gap, TableLayout.PREFERRED, gap>>1, TableLayout.PREFERRED, gap} };

		JPanel content = new JPanel();
		content.setLayout(new TableLayout(size));
		content.add(new JLabel("Value:"), "1,1");
		mTextFieldValue = new JTextField(24);
		content.add(mTextFieldValue, "3,1");
		content.add(new JLabel("(to be written into all selected cells)"), "3,3");

		return content;
	}

	@Override
	public Properties getDialogConfiguration() {
		Properties configuration = new Properties();
		configuration.setProperty(PROPERTY_VALUE, mTextFieldValue.getText());
		return configuration;
	}

	@Override
	public void setDialogConfiguration(Properties configuration) {
		// if the task dialog was opened interactively (ot macro editing) and the clipboard contains a reasonable value,
		// then we assume that the user wants to use that value rather than a previously used value.
		String value = getSingleClipboardValue();
		if (!isInteractive() || value.isEmpty())
			value = configuration.getProperty(PROPERTY_VALUE, "");
		mTextFieldValue.setText(value);
	}

	@Override
	public void setDialogConfigurationToDefault() {
		mTextFieldValue.setText(getSingleClipboardValue());
	}

	/**
	 * @return clipboard content, if it is one value (no TAB and no line break), otherwise an empty String
	 */
	private String getSingleClipboardValue() {
		try {
			String s = (String)Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor);
			if (s == null)
				s = "";
			else
				s = s.trim();

			for (int i=0; i<s.length(); i++)
				if (s.charAt(i) < ' ')
					return "";

			return s;
		}
		catch (Exception e) {
			return "";
		}
	}

	@Override
	public boolean isConfigurable() {
		if (!mTableModel.hasVisibleSelectedRows() || mTable.getSelectedColumns().length == 0) {
			showErrorMessage("No selected cells found.");
			return false;
		}
		return true;
	}

	@Override
	public boolean isConfigurationValid(Properties configuration, boolean isLive) {
		if (isLive && (!mTableModel.hasVisibleSelectedRows() || mTable.getSelectedColumns().length == 0)) {
			showErrorMessage("No selected cells found.");
			return false;
		}
		return true;
	}

	@Override
	public void runTask(Properties configuration) {
		String value = configuration.getProperty(PROPERTY_VALUE, "");

		// get the records first, because changing cell content may change row visibility
		ArrayList<CompoundRecord> recordList = new ArrayList<>();
		for (int row:mTable.getSelectedRows())
			recordList.add(mTableModel.getRecord(row));

		byte[] idcode = null;
		byte[] coords2D = null;
		byte[] coords3D = null;
		boolean isIDCode = isValidIDCode(value);
		boolean structureCheckDone = false;

		int skippedColumnCount = 0;
		for (int viewColumn:mTable.getSelectedColumns()) {
			int column = mTable.convertTotalColumnIndexFromView(viewColumn);
			String specialType = mTableModel.getColumnSpecialType(column);
			boolean changed = false;
			if (specialType == null && !isIDCode) {
				for (CompoundRecord record:recordList)
					record.setData(mTableModel.decodeData(value, column), column);
				mTableModel.finalizeChangeAlphaNumericalColumn(column, 0, mTableModel.getTotalRowCount());
				changed = true;
			}
			if (CompoundTableConstants.cColumnTypeIDCode.equals(specialType)) {
				if (!structureCheckDone && !value.isEmpty()) {
					if (isIDCode) {
						int index = value.indexOf(' ');
						if (index == -1) {
							idcode = value.getBytes();
						}
						else {
							idcode = value.substring(0, index).getBytes();
							byte[] coords = value.substring(index + 1).getBytes();
							if (new IDCodeParserWithoutCoordinateInvention().coordinatesAre3D(idcode, coords))
								coords3D = coords;
							else
								coords2D = coords;
						}
					}
					else {
						StereoMolecule mol = StructureNameResolver.getInstance().resolveRemote(value);
						if (mol != null && mol.getAllAtoms() != 0)
							idcode = new Canonizer(mol).getIDCode().getBytes();
					}
					structureCheckDone = true;
				}

				if (value.isEmpty() || idcode != null) {
					for (CompoundRecord record:recordList) {
						record.setData(idcode, column);
						for (int childColumn=0; childColumn<mTableModel.getTotalColumnCount(); childColumn++) {
							if (mTableModel.getParentColumn(childColumn) == column) {
								String childType = mTableModel.getColumnSpecialType(childColumn);
								record.setData(CompoundTableConstants.cColumnType2DCoordinates.equals(childType) ? coords2D
											 : CompoundTableConstants.cColumnType3DCoordinates.equals(childType) ? coords3D : null, childColumn);
							}
						}
					}
					mTableModel.finalizeChangeChemistryColumn(column, 0, mTableModel.getTotalRowCount(), false);
					changed = true;
				}
			}
			if (!changed)
				skippedColumnCount++;
		}

		if (skippedColumnCount != 0)
			showMessage(skippedColumnCount+" selected column(s) could not take the value and were skipped.\n"
					+ (idcode == null ? "Structure and reaction columns cannot take alphanumerical values."
					    			  : "Alphanumerical columns cannot take chemicals structures or reactions."),
					JOptionPane.INFORMATION_MESSAGE);
	}

	private boolean isValidIDCode(String idcode) {
		if (idcode.isEmpty())
			return false;
		try {
			StereoMolecule mol = new IDCodeParserWithoutCoordinateInvention().getCompactMolecule(idcode);
			return mol != null && mol.getAllAtoms() != 0;
		}
		catch (Exception e) {
			return false;
		}
	}
}
