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

import com.actelion.research.chem.descriptor.DescriptorConstants;
import com.actelion.research.chem.io.CompoundTableConstants;
import com.actelion.research.datawarrior.task.chem.DETaskCalculateChemicalProperties;
import com.actelion.research.datawarrior.task.data.*;
import com.actelion.research.datawarrior.task.filter.DETaskAddNewFilter;
import com.actelion.research.datawarrior.task.table.*;
import com.actelion.research.gui.JProgressDialog;
import com.actelion.research.gui.JScrollableMenu;
import com.actelion.research.gui.hidpi.HiDPIHelper;
import com.actelion.research.table.filter.JCategoryFilterPanel;
import com.actelion.research.table.filter.JFilterPanel;
import com.actelion.research.table.model.CompoundTableModel;
import com.actelion.research.util.DoubleFormat;
import info.clearthought.layout.TableLayout;

import javax.swing.*;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.Properties;

public class DETablePopupMenu extends JPopupMenu implements ActionListener {
    private static final long serialVersionUID = 0x20060904;

    private static final String SET_COLUMN_ALIAS = "Set Column Alias...";
    private static final String SET_COLUMN_DESCRIPTION = "Set Column Description...";
	private static final String SET_COLUMN_REFERENCE = "Set Column Reference...";
	private static final String SET_COLUMN_FONT_SIZE = "Set Column Font Size";
	private static final String SHOW_AS_LINK = "Show As Clickable Link";
	private static final String SET_COLUMN_DATA_TYPE = "Set Column Data Type To";
    private static final String SET_CATEGORY_CUSTOM_ORDER = "Set Category Custom Order...";
	private static final String UPDATE_FORMULA = "Update Formula And Re-Calculate...";
	private static final String UPDATE_PROPERTY = "Re-Calculate '";
	private static final String RECALCULATE_ALL = "Re-Calculate All Columns";
    private static final String NEW_STRUCTURE_FILTER = "New Structure Filter";
    private static final String NEW_SSS_LIST_FILTER = "New SSS-List Filter";
    private static final String NEW_SIM_LIST_FILTER = "New Sim-List Filter";
    private static final String NEW_REACTION_FILTER = "New Reaction Filter";
	private static final String NEW_RETRON_FILTER = "New Retron Filter";
	private static final String NEW_REACTANT_FILTER = "New Reactant Structure Filter";
	private static final String NEW_PRODUCT_FILTER = "New Product Structure Filter";
    private static final String NEW_TEXT_FILTER = "New Text Filter";
    private static final String NEW_SLIDER_FILTER = "New Slider Filter";
    private static final String NEW_CATEGORY_FILTER = "New Category Filter";
    private static final String HIDE_VALUE_COUNT = "Hide Value Count";
    private static final String SHOW_STD_DEVIATION = "Show Standard Deviation";
    private static final String SHOW_ROUNDED_VALUES = "Show Rounded Values...";
    private static final String EXCLUDE_MODIFIER_VALUES = "Exclude Values With Modifiers";
    private static final String SET_STRUCTURE_COLOR = "Set Structure Color...";
	private static final String SET_REACTION_COLOR = "Set Structure Color...";
    private static final String SET_TEXT_COLOR = "Set Text Color...";
    private static final String SET_BACKGROUND_COLOR = "Set Background Color...";
	private static final String WRAP_TEXT_THIS_COLUMN = "wrapCol:";
	private static final String WRAP_TEXT_VISIBLE = "wrapVis:";
	private static final String WRAP_TEXT_SELECTED = "wrapSel:";
	private static final String ALIGN_TEXT_THIS_COLUMN = "alignCol:";
	private static final String ALIGN_TEXT_VISIBLE = "alignVis:";
	private static final String ALIGN_TEXT_SELECTED = "alignSel:";
    private static final String HIDE = "Hide '";
	private static final String HIDE_SELECTED = "Hide Selected Columns";
	private static final String SHOW_ALL = "Show All Columns";
    private static final String SHOW = "Show '";
    private static final String DELETE = "Delete '";
	private static final String DELETE_SELECTED = "Delete Selected Columns";
	private static final String DELETE_HIDDEN = "Delete Hidden Columns";
	private static final String DUPLICATE = "Duplicate '";
	private static final String COPY_FORMAT = "Copy Column Format";
	private static final String PASTE_FORMAT_THIS_COLUMN = "formatCol:";
	private static final String PASTE_FORMAT_VISIBLE = "formatVis:";
	private static final String PASTE_FORMAT_SELECTED = "formatSel:";

	private static final String COPY_TITLE = "Copy Title '";
	private static final String COPY_SELECTED_TITLES = "Copy Selected Titles";
	private static final String TYPE = "type:";
	private static final String SUMMARY = "summary:";
	private static final String HILITE_STRUCTURE = "hiliteS:";
	private static final String HILITE_REACTION = "hiliteR:";

	private static final int MAX_ROWS_FOR_LINK_CHECK = 100;

    private final CompoundTableModel	mTableModel;
	private final int					mColumn;
	private final DEFrame    			mParentFrame;
	private final DEParentPane			mParentPane;
	private final DETableView			mTableView;

	public DETablePopupMenu(DEFrame parent, DEParentPane parentPane, DETableView tableView, int column) {
		super();

        mParentFrame = parent;
        mParentPane = parentPane;
        mTableView = tableView;
		mTableModel = tableView.getTableModel();
		mColumn = column;

		String specialType = mTableModel.getColumnSpecialType(column);

		if (specialType != null) {
			if (specialType.equals(CompoundTableModel.cColumnTypeIDCode)) {
				JMenu filterMenu = new JMenu("New Structure Filter");
				add(filterMenu);
				addItem(filterMenu, "Single Structure", NEW_STRUCTURE_FILTER);
				addItem(filterMenu, "Substructure List", NEW_SSS_LIST_FILTER);
				addItem(filterMenu, "Similar Structure List", NEW_SIM_LIST_FILTER);
				}
			else if (specialType.equals(CompoundTableModel.cColumnTypeRXNCode)) {
				addItem(NEW_REACTION_FILTER);
				addItem(NEW_RETRON_FILTER);
				addItem(NEW_REACTANT_FILTER);
				addItem(NEW_PRODUCT_FILTER);
				}
			}
		else {
			if (mTableModel.isColumnTypeString(column))
				addItem(NEW_TEXT_FILTER);

			if (mTableModel.isColumnTypeDouble(column) && mTableModel.hasNumericalVariance(column))
				addItem(NEW_SLIDER_FILTER);

			if (mTableModel.isColumnTypeCategory(column)
			 && mTableModel.getCategoryCount(column) < JCategoryFilterPanel.cMaxCheckboxCount)
				addItem(NEW_CATEGORY_FILTER);

			if (mTableModel.isColumnTypeRangeCategory(column))
				addItem(NEW_SLIDER_FILTER);
			}

		if (getComponentCount() != 0)
			addSeparator();

		addItem(SET_COLUMN_ALIAS);
		addItem(SET_COLUMN_DESCRIPTION);
		if (specialType == null) {
			int fontSizePercent = com.actelion.research.table.MultiLineCellRenderer.getFontSizePercent(mTableModel, column);
			JMenu fontSizeMenu = new JMenu(SET_COLUMN_FONT_SIZE+" ("+fontSizePercent+"%)");
			for (int percent:com.actelion.research.table.MultiLineCellRenderer.FONT_SIZE_PERCENT) {
				JRadioButtonMenuItem item = new JRadioButtonMenuItem(percent+"%", percent == fontSizePercent);
				item.addActionListener(e -> setRelativeColumnFontSize(percent));
				fontSizeMenu.add(item);
			}
			add(fontSizeMenu);
		}

		if (specialType == null) {
			String forceCategoriesSuffix = mTableModel.isForceCategories(column) ? CompoundTableConstants.cForceCategoriesCode : "";
			JMenu dataTypeMenu = new JMenu(SET_COLUMN_DATA_TYPE);
			add(dataTypeMenu);
			for (int i=0; i<CompoundTableConstants.cDataTypeText.length; i++) {
				JRadioButtonMenuItem dataTypeItem = new JRadioButtonMenuItem(CompoundTableConstants.cDataTypeText[i],
						mTableModel.getExplicitDataType(column) == i);
				dataTypeItem.addActionListener(this);
				dataTypeItem.setActionCommand(TYPE+CompoundTableConstants.cDataTypeCode[i]+forceCategoriesSuffix);
				dataTypeMenu.add(dataTypeItem);
				}

			dataTypeMenu.addSeparator();

			forceCategoriesSuffix = mTableModel.isForceCategories(column) ? "" : CompoundTableConstants.cForceCategoriesCode;
			JCheckBoxMenuItem categoryItem = new JCheckBoxMenuItem("Force Categories", mTableModel.isForceCategories(column));
			categoryItem.addActionListener(this);
			categoryItem.setActionCommand(TYPE+CompoundTableConstants.cDataTypeCode[mTableModel.getExplicitDataType(column)]+forceCategoriesSuffix);
			dataTypeMenu.add(categoryItem);
			}

		addItem(SET_COLUMN_REFERENCE);

		if (DETaskSetCategoryCustomOrder.columnQualifies(mTableModel, column)) {
	        addSeparator();
			addItem(SET_CATEGORY_CUSTOM_ORDER);
			}

		String formula = mTableModel.getColumnProperty(column, CompoundTableConstants.cColumnPropertyFormula);
		String property = mTableModel.getColumnProperty(column, CompoundTableConstants.cColumnPropertyCompoundProperty);
		if (formula != null || property != null) {
			addSeparator();
			if (formula != null)
				addItem(UPDATE_FORMULA);
			else if (property != null)
				addItem(UPDATE_PROPERTY+mTableModel.getColumnTitle(mColumn)+"'");

			for (int i=0; i<mTableModel.getTotalColumnCount(); i++) {
				if (i != column
				 && (mTableModel.getColumnProperty(i, CompoundTableConstants.cColumnPropertyFormula) != null
				  || mTableModel.getColumnProperty(i, CompoundTableConstants.cColumnPropertyCompoundProperty) != null)) {
					addItem(RECALCULATE_ALL);
					break;
					}
				}
			}

 		if (mTableModel.isColumnTypeDouble(column)) {
			addSeparator();
			JMenu summaryModeMenu = new JMenu("Show Multiple Values As");
            add(summaryModeMenu);
            for (int i=0; i<CompoundTableConstants.cSummaryModeText.length; i++) {
                JRadioButtonMenuItem summaryItem = new JRadioButtonMenuItem(CompoundTableConstants.cSummaryModeText[i],
                        mTableModel.getColumnSummaryMode(column) == i);
                summaryItem.addActionListener(this);
	            summaryItem.setActionCommand(SUMMARY+CompoundTableConstants.cSummaryModeCode[i]);
                summaryModeMenu.add(summaryItem);
                }
            summaryModeMenu.addSeparator();
            JCheckBoxMenuItem menuItem1 = new JCheckBoxMenuItem(HIDE_VALUE_COUNT);
            menuItem1.setState(mTableModel.isColumnSummaryCountHidden(column));
            menuItem1.setEnabled(mTableModel.getColumnSummaryMode(column) != CompoundTableConstants.cSummaryModeNormal);
            menuItem1.addActionListener(this);
            summaryModeMenu.add(menuItem1);

            if (!mTableModel.isColumnTypeDate(column)) {
	            JCheckBoxMenuItem menuItem2 = new JCheckBoxMenuItem(SHOW_STD_DEVIATION);
	            menuItem2.setState(mTableModel.isColumnStdDeviationShown(column));
	            menuItem2.setEnabled(mTableModel.getColumnSummaryMode(column) == CompoundTableConstants.cSummaryModeMean);
	            menuItem2.addActionListener(this);
	            summaryModeMenu.add(menuItem2);

	            addItem(SHOW_ROUNDED_VALUES);

	            if (mTableModel.isColumnWithModifiers(column)) {
	                addCheckBoxMenuItem(EXCLUDE_MODIFIER_VALUES, mTableModel.getColumnModifierExclusion(column));
	                }
			    }
			}

		if (mTableModel.getColumnSpecialType(column) == null) {
            addSeparator();
			boolean hasSelectedTextColumns = (getVisibleTextColumns(true).length != 0);
			boolean hasVisibleTextColumns = (getVisibleTextColumns(false).length != 0);
			JMenu wrapMenu = new JMenu("Wrap Text Of");
			wrapMenu.add(buildWrapTextItem("'"+mTableModel.getColumnTitle(mColumn)+"'", WRAP_TEXT_THIS_COLUMN, mTableView.getTextWrapping(column)));
			if (hasSelectedTextColumns)
				wrapMenu.add(buildWrapTextItem("Selected Columns", WRAP_TEXT_SELECTED, areAllTextColumnsWrapped(true)));
			if (hasVisibleTextColumns)
				wrapMenu.add(buildWrapTextItem("Visible Columns", WRAP_TEXT_VISIBLE, areAllTextColumnsWrapped(false)));
			add(wrapMenu);

			JMenu alignMenu = new JMenu("Align Text Of");
			alignMenu.add(buildAlignmentMenu("'"+mTableModel.getColumnTitle(mColumn)+"'", ALIGN_TEXT_THIS_COLUMN, mTableView.getTextAlignment(column)));
			if (hasSelectedTextColumns)
				alignMenu.add(buildAlignmentMenu("Selected Columns", ALIGN_TEXT_SELECTED, getCommonTextAlignment(getVisibleTextColumns(true))));
			if (hasVisibleTextColumns)
				alignMenu.add(buildAlignmentMenu("Visible Columns", ALIGN_TEXT_VISIBLE, getCommonTextAlignment(getVisibleTextColumns(false))));
			add(alignMenu);

			if (qualifiesAsLinkColumn(column))
				addCheckBoxMenuItem(SHOW_AS_LINK, isLinkColumn(column));
		    }

		addSeparator();
        if (CompoundTableModel.cColumnTypeIDCode.equals(specialType)) {
			JMenu hiliteModeMenu = new JMenu("Highlight Structure By");
            add(hiliteModeMenu);
            for (int i=0; i<CompoundTableConstants.cStructureHiliteModeText.length; i++) {
                JRadioButtonMenuItem hiliteItem = new JRadioButtonMenuItem(CompoundTableConstants.cStructureHiliteModeText[i],
                        mTableModel.getHiliteMode(mColumn) == i);
                hiliteItem.addActionListener(this);
	            hiliteItem.setActionCommand(HILITE_STRUCTURE+CompoundTableConstants.cStructureHiliteModeCode[i]);
                hiliteModeMenu.add(hiliteItem);
                }
        	addItem(SET_STRUCTURE_COLOR);
        	}
		else if (CompoundTableModel.cColumnTypeRXNCode.equals(specialType)) {
			JMenu hiliteModeMenu = new JMenu("Highlight Reaction By");
			add(hiliteModeMenu);
			for (int i=0; i<CompoundTableConstants.cReactionHiliteModeText.length; i++) {
				JRadioButtonMenuItem hiliteItem = new JRadioButtonMenuItem(CompoundTableConstants.cReactionHiliteModeText[i],
						mTableModel.getHiliteMode(mColumn) == i);
				hiliteItem.addActionListener(this);
				hiliteItem.setActionCommand(HILITE_REACTION+CompoundTableConstants.cReactionHiliteModeCode[i]);
				hiliteModeMenu.add(hiliteItem);
				}
			addItem(SET_REACTION_COLOR);
			}
        else {
        	addItem(SET_TEXT_COLOR);
        	}
		addItem(SET_BACKGROUND_COLOR);

		addSeparator();
		addItem(DUPLICATE+mTableModel.getColumnTitle(column)+"'");
		addItem(COPY_FORMAT);
		if (DEColumnFormat.hasCopy()) {
			JMenu pasteFormatMenu = new JMenu("Paste Column Format To");
			addItem(pasteFormatMenu, "'"+mTableModel.getColumnTitle(mColumn)+"'", PASTE_FORMAT_THIS_COLUMN);
			int[] selectedColumn = mTableView.getSelectedColumns();
			if (selectedColumn != null && selectedColumn.length > 1)
				addItem(pasteFormatMenu, "Selected Columns", PASTE_FORMAT_SELECTED);
			addItem(pasteFormatMenu, "Visible Columns", PASTE_FORMAT_VISIBLE);
			add(pasteFormatMenu);
			}

		int[] hiddenColumn = mTableView.createHiddenColumnList();

		int selectionCount = 0;
		JTable table = tableView.getTable();
		for (int i=0; i<table.getColumnCount(); i++)
			if (table.isColumnSelected(i))
				selectionCount++;

		addSeparator();
		if (selectionCount > 1)
			addItem(COPY_SELECTED_TITLES);
		addItem(COPY_TITLE+mTableModel.getColumnTitle(column)+"'");

		addSeparator();
		if (selectionCount > 1)
			addItem(DELETE_SELECTED);
		addItem(DELETE+mTableModel.getColumnTitle(column)+"'");
		if (hiddenColumn.length != 0)
			addItem(DELETE_HIDDEN);

		addSeparator();

		if (selectionCount > 1)
			addItem(HIDE_SELECTED);
		addItem(HIDE+mTableModel.getColumnTitle(column)+"'");

		if (hiddenColumn.length != 0) {
			addSeparator();

			if (hiddenColumn.length == 1)
				addItem(SHOW+mTableModel.getColumnTitle(hiddenColumn[0])+"'");
			else {
				addItem(SHOW_ALL);
				JMenu showMenu = new JScrollableMenu("Show Column");
				add(showMenu);
				for (int hd:hiddenColumn)
					addItem(showMenu, mTableModel.getColumnTitle(hd), SHOW+mTableModel.getColumnTitle(hd)+"'");
				}
			}

		addSeparator();
		DETable zoomTable = mTableView.getTable();
		JMenu zoomMenu = new JMenu("Zoom Table ("+Math.round(100*zoomTable.getZoom())+"%)");
		JMenuItem zoomIn = new JMenuItem("Zoom In (Ctrl + Mouse Wheel)");
		zoomIn.addActionListener(e -> zoomTable.zoom(DETable.ZOOM_STEP));
		zoomMenu.add(zoomIn);
		JMenuItem zoomOut = new JMenuItem("Zoom Out");
		zoomOut.addActionListener(e -> zoomTable.zoom(1.0 / DETable.ZOOM_STEP));
		zoomMenu.add(zoomOut);
		JMenuItem zoomReset = new JMenuItem("Back To 100%");
		zoomReset.addActionListener(e -> zoomTable.zoom(1.0 / zoomTable.getZoom()));
		zoomMenu.add(zoomReset);
		add(zoomMenu);
		}

	private JCheckBoxMenuItem buildWrapTextItem(String name, String prefix, boolean isSelected) {
		JCheckBoxMenuItem item = new JCheckBoxMenuItem(name, isSelected);
		item.setActionCommand(prefix);
		item.addActionListener(this);
		return item;
		}

	private JMenu buildAlignmentMenu(String name, String prefix, int selectedAlignment) {
		JMenu menu = new JMenu(name);
		for (int i=0; i<DETaskSetTextAlignment.ALIGNMENT_CODE.length; i++) {
			JRadioButtonMenuItem item = new JRadioButtonMenuItem(DETaskSetTextAlignment.ALIGNMENT_CODE[i],i == selectedAlignment);
			item.setActionCommand(prefix+i);
			item.addActionListener(this);
			menu.add(item);
			}
		return menu;
		}

	private int getCommonTextAlignment(int[] column) {
		if (column.length == 0)
			return -1;

		int alignment = mTableView.getTextAlignment(column[0]);
		for (int i=1; i<column.length; i++)
			if (alignment != mTableView.getTextAlignment(column[i]))
				return -1;

		return alignment;
		}

	/**
	 * Sets the font size of the column's cells in percent of the table's font size.
	 * 100% is stored as no property.
	 * @param percent
	 */
	private void setRelativeColumnFontSize(int percent) {
		java.util.HashMap<String,String> properties = new java.util.HashMap<>();
		properties.put(com.actelion.research.table.MultiLineCellRenderer.cColumnPropertyFontSize, (percent == 100) ? null : Integer.toString(percent));
		new DETaskSetColumnProperties(mParentFrame, mColumn, properties, false).defineAndRun();
		mTableView.getTable().repaint();
		}

	private void addItem(String text) {
        JMenuItem menuItem = new JMenuItem(text);
        menuItem.addActionListener(this);
        add(menuItem);
	    }

	private void addItem(JMenuItem menu, String text, String actionCommand) {
        JMenuItem menuItem = new JMenuItem(text);
        menuItem.setActionCommand(actionCommand);
        menuItem.addActionListener(this);
        menu.add(menuItem);
	    }

	private void addCheckBoxMenuItem(String text, boolean state) {
        JCheckBoxMenuItem menuItem = new JCheckBoxMenuItem(text);
        menuItem.setState(state);
        menuItem.addActionListener(this);
        add(menuItem);
	    }

	public void actionPerformed(ActionEvent e) {
		String command = e.getActionCommand();
		if (command.startsWith(TYPE)) {
			boolean forceCategories = false;
			if (command.endsWith(CompoundTableConstants.cForceCategoriesCode)) {
				command = command.substring(0, command.length() - CompoundTableConstants.cForceCategoriesCode.length());
				forceCategories = true;
				}
			int type = decodeItem(command.substring(TYPE.length()), CompoundTableConstants.cDataTypeCode);
			new DETaskSetColumnDataType(mParentFrame, mTableModel, mColumn, type, forceCategories).defineAndRun();
			return;
			}
		if (command.startsWith(SUMMARY)) {
			int summaryMode = decodeItem(command.substring(SUMMARY.length()), CompoundTableConstants.cSummaryModeCode);
            new DETaskSetNumericalColumnDisplayMode(mParentFrame, mTableModel, mColumn, summaryMode, -1, -1, -1, -1, -1).defineAndRun();
	        return;
	        }
		if (command.startsWith(HILITE_STRUCTURE)) {
			int hiliteMode = decodeItem(command.substring(HILITE_STRUCTURE.length()), CompoundTableConstants.cStructureHiliteModeCode);
	        new DETaskSetStructureHiliteMode(mParentFrame, mTableModel, mColumn, hiliteMode).defineAndRun();
            return;
	        }
		if (command.startsWith(HILITE_REACTION)) {
		int hiliteMode = decodeItem(command.substring(HILITE_REACTION.length()), CompoundTableConstants.cReactionHiliteModeCode);
			new DETaskSetReactionHiliteMode(mParentFrame, mTableModel, mColumn, hiliteMode).defineAndRun();
			return;
			}
		if (e.getActionCommand().equals(SET_COLUMN_ALIAS)) {
			String alias = (String)JOptionPane.showInputDialog(
					mParentFrame,
					"Column Alias to be used for '"+mTableModel.getColumnTitleNoAlias(mColumn)+"'",
					"Set Column Alias",
					JOptionPane.QUESTION_MESSAGE,
					null,
					null,
					mTableModel.getColumnTitle(mColumn));
			if (alias != null)    // if not canceled
				new DETaskSetColumnAlias(mParentFrame, mTableModel, mColumn, alias).defineAndRun();
			}
		if (e.getActionCommand().equals(SET_COLUMN_DESCRIPTION)) {
			String description = (String)JOptionPane.showInputDialog(
					mParentFrame,
					"Column Description for '"+mTableModel.getColumnTitle(mColumn)+"'",
					"Set Column Description",
					JOptionPane.QUESTION_MESSAGE,
					null,
					null,
					mTableModel.getColumnDescription(mColumn));
			if (description != null)	// if not canceled
				new DETaskSetColumnDescription(mParentFrame, mTableModel, mColumn, description).defineAndRun();
			}
		if (e.getActionCommand().equals(SET_COLUMN_REFERENCE)) {
			new DETaskSetColumnReference(mParentFrame, mTableModel, mColumn).defineAndRun();
			}
		else if (e.getActionCommand().equals(UPDATE_FORMULA)) {
			String formula = mTableModel.getColumnProperty(mColumn, CompoundTableConstants.cColumnPropertyFormula);
			new DETaskAddCalculatedValues(mParentFrame, mTableModel, mColumn, formula, true).defineAndRun();
			}
		else if (e.getActionCommand().startsWith(UPDATE_PROPERTY)) {
			String property = mTableModel.getColumnProperty(mColumn, CompoundTableConstants.cColumnPropertyCompoundProperty);
			int index = property.indexOf('@');
			int idcodeColumn = mTableModel.findColumn(property.substring(index+1));
			new DETaskCalculateChemicalProperties(mParentFrame, property.substring(0, index), idcodeColumn, mColumn).defineAndRun();
			}
		else if (e.getActionCommand().equals(RECALCULATE_ALL)) {
			final JProgressDialog progressDialog = new JProgressDialog(mParentFrame);
			// we need to make sure that cilumns are calculated one after another
			Thread calculationThread = new Thread(() -> {
				for (int column=0; column<mTableModel.getTotalColumnCount(); column++) {
					String formula = mTableModel.getColumnProperty(column, CompoundTableConstants.cColumnPropertyFormula);
					String property = mTableModel.getColumnProperty(column, CompoundTableConstants.cColumnPropertyCompoundProperty);
					if (formula != null) {
						DETaskAddCalculatedValues task = new DETaskAddCalculatedValues(mParentFrame, mTableModel, column, formula, false);
						Properties configuration = task.getPredefinedConfiguration();
						task.execute(configuration, progressDialog);
						}
					else if (property != null) {
						int index = property.indexOf('@');
						int idcodeColumn = mTableModel.findColumn(property.substring(index+1));
						DETaskCalculateChemicalProperties task = new DETaskCalculateChemicalProperties(mParentFrame, property.substring(0, index), idcodeColumn, column);
						Properties configuration = task.getPredefinedConfiguration();
						task.execute(configuration, progressDialog);
						}
					}
				progressDialog.close();
				});
			calculationThread.setPriority(Thread.MIN_PRIORITY);
			calculationThread.start();
			}
		else if (e.getActionCommand().equals(SET_CATEGORY_CUSTOM_ORDER)) {
			new DETaskSetCategoryCustomOrder(mParentFrame, mTableModel, mColumn).defineAndRun();
			}
        else if (e.getActionCommand().startsWith("New ") && e.getActionCommand().endsWith(" Filter")) {
            DEPruningPanel pruningPanel = mTableView.getParentPane().getPruningPanel();
            if (e.getActionCommand().equals(NEW_STRUCTURE_FILTER)) {
                addDefaultDescriptors(mColumn);
            	new DETaskAddNewFilter(mParentFrame, pruningPanel, mColumn, JFilterPanel.FILTER_TYPE_STRUCTURE, null).defineAndRun();
                }
            else if (e.getActionCommand().equals(NEW_SSS_LIST_FILTER)) {
                addDefaultDescriptors(mColumn);
            	new DETaskAddNewFilter(mParentFrame, pruningPanel, mColumn, JFilterPanel.FILTER_TYPE_SSS_LIST, null).defineAndRun();
                }
            else if (e.getActionCommand().equals(NEW_SIM_LIST_FILTER)) {
                addDefaultDescriptors(mColumn);
            	new DETaskAddNewFilter(mParentFrame, pruningPanel, mColumn, JFilterPanel.FILTER_TYPE_SIM_LIST, null).defineAndRun();
                }
            else if (e.getActionCommand().equals(NEW_REACTION_FILTER)) {
                addDefaultDescriptors(mColumn);
            	new DETaskAddNewFilter(mParentFrame, pruningPanel, mColumn, JFilterPanel.FILTER_TYPE_REACTION, null).defineAndRun();
                }
			else if (e.getActionCommand().equals(NEW_RETRON_FILTER)) {
				addDefaultDescriptors(mColumn);
				new DETaskAddNewFilter(mParentFrame, pruningPanel, mColumn, JFilterPanel.FILTER_TYPE_RETRON, null).defineAndRun();
				}
			else if (e.getActionCommand().equals(NEW_REACTANT_FILTER)) {
				addDefaultDescriptors(mColumn);
				new DETaskAddNewFilter(mParentFrame, pruningPanel, mColumn, JFilterPanel.FILTER_TYPE_STRUCTURE, CompoundTableConstants.cReactionPartReactants).defineAndRun();
				}
			else if (e.getActionCommand().equals(NEW_PRODUCT_FILTER)) {
				addDefaultDescriptors(mColumn);
				new DETaskAddNewFilter(mParentFrame, pruningPanel, mColumn, JFilterPanel.FILTER_TYPE_STRUCTURE, CompoundTableConstants.cReactionPartProducts).defineAndRun();
				}
            else if (e.getActionCommand().equals(NEW_TEXT_FILTER)) {
            	new DETaskAddNewFilter(mParentFrame, pruningPanel, mColumn, JFilterPanel.FILTER_TYPE_TEXT, null).defineAndRun();
                }
            else if (e.getActionCommand().equals(NEW_SLIDER_FILTER)) {
            	new DETaskAddNewFilter(mParentFrame, pruningPanel, mColumn, JFilterPanel.FILTER_TYPE_DOUBLE, null).defineAndRun();
                }
            else if (e.getActionCommand().equals(NEW_CATEGORY_FILTER)) {
            	new DETaskAddNewFilter(mParentFrame, pruningPanel, mColumn, JFilterPanel.FILTER_TYPE_CATEGORY, null).defineAndRun();
                }
            }
        else if (e.getActionCommand().equals(HIDE_VALUE_COUNT)) {
			new DETaskSetNumericalColumnDisplayMode(mParentFrame, mTableModel, mColumn, -1,
					mTableModel.isColumnSummaryCountHidden(mColumn) ? 0 : 1, -1, -1, -1, -1).defineAndRun();
			}
        else if (e.getActionCommand().equals(SHOW_STD_DEVIATION)) {
			new DETaskSetNumericalColumnDisplayMode(mParentFrame, mTableModel, mColumn, -1, -1,
					mTableModel.isColumnStdDeviationShown(mColumn) ? 1 : 0, -1, -1, -1).defineAndRun();
			}
        else if (e.getActionCommand().equals(SHOW_ROUNDED_VALUES)) {
			int oldMode = mTableModel.getColumnRoundingMode(mColumn);
			double oldValue = mTableModel.getColumnRoundingValue(mColumn);
			final JComboBox<String> comboBoxRoundingMode = new JComboBox<>(DoubleFormat.ROUNDING_MODE_TEXT);
			final JTextField textFieldRounddingValue = new JTextField(6);
			comboBoxRoundingMode.addActionListener(ae -> textFieldRounddingValue.setEnabled(comboBoxRoundingMode.getSelectedIndex() != DoubleFormat.ROUNDING_MODE_NONE));
			comboBoxRoundingMode.setSelectedIndex(oldMode);
			textFieldRounddingValue.setText(Double.toString(oldValue));
			int gap = HiDPIHelper.scale(8);
			double[][] size = { {gap, TableLayout.PREFERRED, gap, TableLayout.PREFERRED, gap},
								{gap, TableLayout.PREFERRED, gap, TableLayout.PREFERRED, 2*gap} };
			JPanel roundignPanel = new JPanel();
			roundignPanel.setLayout(new TableLayout(size));
			roundignPanel.add(new JLabel("Rounding mode:"), "1,1");
			roundignPanel.add(comboBoxRoundingMode, "3,1");
			roundignPanel.add(new JLabel("Rounding value:"), "1,3");
			roundignPanel.add(textFieldRounddingValue, "3,3");
            if (JOptionPane.showConfirmDialog(mParentFrame, roundignPanel, "Set Rounding Options", JOptionPane.OK_CANCEL_OPTION)
					== JOptionPane.OK_OPTION) {
				int newMode = comboBoxRoundingMode.getSelectedIndex();
				try {
					double newValue = Double.parseDouble(textFieldRounddingValue.getText());
					if (newMode == DoubleFormat.ROUNDING_MODE_SIGNIFICANT_DIGITS && (newValue <= 0 || (int)newValue != newValue))
						JOptionPane.showMessageDialog(mParentFrame, "Rounding mode 'Significant Digits' requires a positive integer value!", "Invalid Rounding Value", JOptionPane.ERROR_MESSAGE);
					else if (newMode == DoubleFormat.ROUNDING_MODE_MULTIPLE_OF && newValue <= 0)
						JOptionPane.showMessageDialog(mParentFrame, "Rounding mode 'Multiple Of' requires a positive rounding value!", "Invalid Rounding Value", JOptionPane.ERROR_MESSAGE);
					else if (newMode != oldMode || (newMode != DoubleFormat.ROUNDING_MODE_NONE && oldValue != newValue))
						new DETaskSetNumericalColumnDisplayMode(mParentFrame, mTableModel, mColumn, -1, -1, -1, newMode, newValue, -1).defineAndRun();
					}
				catch (NumberFormatException nfe) {
					JOptionPane.showMessageDialog(mParentFrame, "Rounding value is not numerical!", "Invalid Rounding Value", JOptionPane.ERROR_MESSAGE);
					}
                }
            }
        else if (e.getActionCommand().equals(EXCLUDE_MODIFIER_VALUES)) {
			new DETaskSetNumericalColumnDisplayMode(mParentFrame, mTableModel, mColumn, -1, -1, -1, -1, -1, mTableModel.getColumnModifierExclusion(mColumn) ? 0 : 1).defineAndRun();
            }
		else if (e.getActionCommand().equals(SHOW_AS_LINK)) {
			// same lookup properties as a new 'Weblink' column gets; null values remove them
			boolean isLink = isLinkColumn(mColumn);
			java.util.HashMap<String,String> properties = new java.util.HashMap<>();
			properties.put(CompoundTableModel.cColumnPropertyLookupCount, isLink ? null : "1");
			properties.put(CompoundTableModel.cColumnPropertyLookupIsUserSet, isLink ? null : "true");
			properties.put(CompoundTableModel.cColumnPropertyLookupName+"0", isLink ? null : mTableModel.getColumnTitleNoAlias(mColumn));
			properties.put(CompoundTableModel.cColumnPropertyLookupURL+"0", isLink ? null : "%s");
			properties.put(CompoundTableModel.cColumnPropertyLookupEncode+"0", isLink ? null : "false");
			new DETaskSetColumnProperties(mParentFrame, mColumn, properties, false).defineAndRun();
			mTableView.getTable().repaint();
			}
        else if (e.getActionCommand().equals(SET_TEXT_COLOR)
       		  || e.getActionCommand().equals(SET_STRUCTURE_COLOR)
			  || e.getActionCommand().equals(SET_REACTION_COLOR)) {
        	new DETaskSetTextColor(mParentFrame, mParentPane.getMainPane(), mTableView, mColumn).defineAndRun();
        	}
        else if (e.getActionCommand().equals(SET_BACKGROUND_COLOR)) {
        	new DETaskSetTextBackgroundColor(mParentFrame, mParentPane.getMainPane(), mTableView, mColumn).defineAndRun();
        	}
        else if (e.getActionCommand().equals(WRAP_TEXT_THIS_COLUMN)) {
			new DETaskSetTextWrapping(mParentFrame, mTableView, convertToList(mColumn), !mTableView.getTextWrapping(mColumn)).defineAndRun();
            }
		else if (e.getActionCommand().equals(WRAP_TEXT_SELECTED)) {
			new DETaskSetTextWrapping(mParentFrame, mTableView, getVisibleTextColumns(true), areAllTextColumnsWrapped(true)).defineAndRun();
			}
		else if (e.getActionCommand().equals(WRAP_TEXT_VISIBLE)) {
			new DETaskSetTextWrapping(mParentFrame, mTableView, getVisibleTextColumns(false), areAllTextColumnsWrapped(false)).defineAndRun();
			}
		else if (e.getActionCommand().startsWith(ALIGN_TEXT_THIS_COLUMN)) {
			int alignment = Integer.parseInt(e.getActionCommand().substring(ALIGN_TEXT_THIS_COLUMN.length()));
			new DETaskSetTextAlignment(mParentFrame, mTableView, convertToList(mColumn), alignment).defineAndRun();
			}
		else if (e.getActionCommand().startsWith(ALIGN_TEXT_SELECTED)) {
			int alignment = Integer.parseInt(e.getActionCommand().substring(ALIGN_TEXT_SELECTED.length()));
			new DETaskSetTextAlignment(mParentFrame, mTableView, getVisibleTextColumns(true), alignment).defineAndRun();
		}
		else if (e.getActionCommand().startsWith(ALIGN_TEXT_VISIBLE)) {
			int alignment = Integer.parseInt(e.getActionCommand().substring(ALIGN_TEXT_VISIBLE.length()));
			new DETaskSetTextAlignment(mParentFrame, mTableView, getVisibleTextColumns(false), alignment).defineAndRun();
		}
        else if (e.getActionCommand().startsWith(HIDE)) {
            new DETaskHideTableColumns(mParentFrame, mTableView, mTableModel, convertToList(mColumn)).defineAndRun();
            }
		else if (e.getActionCommand().startsWith(HIDE_SELECTED)) {
			int[] selectedColumn = mTableView.getSelectedColumns();
			if (selectedColumn == null)
				JOptionPane.showMessageDialog(mParentFrame, "No columns selected.");
			else
				new DETaskHideTableColumns(mParentFrame, mTableView, mTableModel, selectedColumn).defineAndRun();
			}
		else if (e.getActionCommand().startsWith(SHOW_ALL)) {
			new DETaskShowTableColumns(mParentFrame, mTableView, mTableView.createHiddenColumnList()).defineAndRun();
			}
        else if (e.getActionCommand().startsWith(SHOW)) {
        	int column = mTableModel.findColumn(e.getActionCommand().substring(SHOW.length(), e.getActionCommand().length()-1));
            new DETaskShowTableColumns(mParentFrame, mTableView, convertToList(column)).defineAndRun();
            }
		else if (e.getActionCommand().startsWith(DUPLICATE)) {
			new DETaskDuplicateColumn(mParentFrame, mTableModel, mColumn).defineAndRun();
			}
		else if (e.getActionCommand().equals(COPY_FORMAT)) {
			DEColumnFormat.copy(mParentPane.getMainPane(), mTableView, mColumn);
			}
		else if (e.getActionCommand().startsWith(PASTE_FORMAT_THIS_COLUMN)) {
			DEColumnFormat.paste(mParentFrame, mParentPane.getMainPane(), mTableView, convertToList(mColumn));
			}
		else if (e.getActionCommand().equals(PASTE_FORMAT_SELECTED)) {
			DEColumnFormat.paste(mParentFrame, mParentPane.getMainPane(), mTableView, mTableView.getSelectedColumns());
			}
		else if (e.getActionCommand().equals(PASTE_FORMAT_VISIBLE)) {
			DEColumnFormat.paste(mParentFrame, mParentPane.getMainPane(), mTableView, getVisibleColumns());
			}
		else if (e.getActionCommand().startsWith(COPY_TITLE)) {
			copyColumnTitles(convertToList(mColumn));
			}
		else if (e.getActionCommand().equals(COPY_SELECTED_TITLES)) {
			copyColumnTitles(mTableView.getSelectedColumns());
			}
		else if (e.getActionCommand().startsWith(DELETE)) {
	        int doDelete = JOptionPane.showConfirmDialog(mParentFrame,
                    "Do you really want to delete the column '"+mTableModel.getColumnTitle(mColumn)+"'?",
                    "Delete Column?",
                    JOptionPane.OK_CANCEL_OPTION);
	        if (doDelete == JOptionPane.OK_OPTION)
	        	new DETaskDeleteColumns(mParentFrame, mTableModel, convertToList(mColumn)).defineAndRun();
			}
		else if (e.getActionCommand().startsWith(DELETE_SELECTED)) {
			int[] selectedColumn = mTableView.getSelectedColumns();
			if (selectedColumn == null) {
				JOptionPane.showMessageDialog(mParentFrame, "No columns selected.");
				}
			else {
				int doDelete = JOptionPane.showConfirmDialog(mParentFrame,
						"Do you really want to delete all selected columns?",
						"Delete Column?",
						JOptionPane.OK_CANCEL_OPTION);
				if (doDelete == JOptionPane.OK_OPTION)
					new DETaskDeleteColumns(mParentFrame, mTableModel, selectedColumn).defineAndRun();
				}
			}
		else if (e.getActionCommand().equals(DELETE_HIDDEN)) {
			int doDelete = JOptionPane.showConfirmDialog(mParentFrame,
					"Do you really want to delete all hidden columns?",
					"Delete Hidden Columns?",
					JOptionPane.OK_CANCEL_OPTION);
			if (doDelete == JOptionPane.OK_OPTION)
				new DETaskDeleteColumns(mParentFrame, mTableModel, mTableView.createHiddenColumnList()).defineAndRun();
			}
		}

	/**
	 * Copies the titles of the given columns, as shown in the table header, tab-separated
	 * to the clipboard, such that they can be pasted as one header row into a spreadsheet.
	 * @param column total column indexes in table order
	 */
	private void copyColumnTitles(int[] column) {
		if (column != null) {
			StringBuilder sb = new StringBuilder();
			for (int i=0; i<column.length; i++) {
				if (i != 0)
					sb.append('\t');
				sb.append(mTableModel.getColumnTitle(column[i]));
				}
			Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(sb.toString()), null);
			}
		}

	private int[] convertToList(int column) {
    	int[] columnList = new int[1];
    	columnList[0] = column;
		return columnList;
		}

	private int[] getVisibleColumns() {
		int[] column = new int[mTableView.getTable().getColumnCount()];
		for (int i=0; i<column.length; i++)
			column[i] = mTableView.getTable().convertTotalColumnIndexFromView(i);
		return column;
	}

	/**
	 * @return all visible plain columns, i.e. those without special type
	 */
	private int[] getVisibleTextColumns(boolean selected) {
		ArrayList<Integer> columnList = new ArrayList<>();
		for (int column=0; column<mTableModel.getTotalColumnCount(); column++)
			if (mTableModel.getColumnSpecialType(column) == null && mTableView.isColumnVisible(column)
			 && (!selected || mTableView.isColumnSelected(column)))
				columnList.add(column);
		return columnList.stream().mapToInt(Integer::intValue).toArray();
		}

	private boolean areAllTextColumnsWrapped(boolean selected) {
		int[] columnList = getVisibleTextColumns(selected);
		for (int column:columnList)
			if (!mTableView.getTextWrapping(column))
				return false;
		return columnList.length != 0;
		}

	private boolean qualifiesAsLinkColumn(int column) {
		if (mTableModel.getColumnProperty(column, CompoundTableModel.cColumnPropertyLookupCount) != null
		 && !"true".equals(mTableModel.getColumnProperty(column, CompoundTableModel.cColumnPropertyLookupIsUserSet)))
			return false;

		int rows = Math.min(mTableModel.getTotalRowCount(), MAX_ROWS_FOR_LINK_CHECK);
		int foundCount = 0;
		int entryCount = 0;
		for (int row=0; row<rows; row++) {
			String[] entries = mTableModel.separateEntries(mTableModel.getTotalValueAt(row, column));
			for (String entry : entries) {
				entry = entry.trim();
				if (!entry.isEmpty()) {
					entryCount++;
					if (DELinkOpener.qualifiesAsLink(entry, false))
						foundCount++;
				}
			}
		}

		// if at least 10% of all entries looks like file or web links
		return foundCount != 0 && entryCount / foundCount < 10;
	}

	/**
	 * @param column
	 * @return whether the column is shown as clickable link to the cell content itself
	 */
	private boolean isLinkColumn(int column) {
		return "true".equals(mTableModel.getColumnProperty(column, CompoundTableModel.cColumnPropertyLookupIsUserSet));
		}

	/**
	 * Tries to find item in itemList. If successful it returns the list index.
	 * If item is null or item is not found, defaultIndex is returned.
	 * @param item
	 * @param itemList
	 * @return
	 */
	private int decodeItem(String item, String[] itemList) {
		for (int i=0; i<itemList.length; i++)
			if (item.equals(itemList[i]))
				return i;
		return -1;  // should never happen
		}

	private void addDefaultDescriptors(int column) {
		if (mTableModel.isColumnTypeStructure(column)) {
			String ffpName = DescriptorConstants.DESCRIPTOR_FFP512.shortName;
			if (!mTableModel.hasDescriptorColumn(column, ffpName, null))
				mTableModel.addDescriptorColumn(column, ffpName, null);
			}

		if (mTableModel.isColumnTypeReaction(column)) {
			String ffpName = DescriptorConstants.DESCRIPTOR_FFP512.shortName;
			if (!mTableModel.hasDescriptorColumn(column, ffpName, CompoundTableConstants.cReactionPartReactants))
				mTableModel.addDescriptorColumn(column, ffpName, CompoundTableConstants.cReactionPartReactants);
			if (!mTableModel.hasDescriptorColumn(column, ffpName, CompoundTableConstants.cReactionPartProducts))
				mTableModel.addDescriptorColumn(column, ffpName, CompoundTableConstants.cReactionPartProducts);

			String rxnDescName = DescriptorConstants.DESCRIPTOR_ReactionFP.shortName;
			if (!mTableModel.hasDescriptorColumn(column, rxnDescName, null))
				mTableModel.addDescriptorColumn(column, rxnDescName, null);
			}
        }
    }
