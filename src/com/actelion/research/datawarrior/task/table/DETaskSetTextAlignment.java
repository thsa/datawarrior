package com.actelion.research.datawarrior.task.table;

import com.actelion.research.datawarrior.DETableView;
import com.actelion.research.datawarrior.task.AbstractMultiColumnTask;
import com.actelion.research.gui.hidpi.HiDPIHelper;
import com.actelion.research.table.MultiLineCellRenderer;
import info.clearthought.layout.TableLayout;

import javax.swing.*;
import java.awt.*;
import java.util.Properties;

public class DETaskSetTextAlignment extends AbstractMultiColumnTask {
	public static final String TASK_NAME = "Set Text Alignment";

	private static final String PROPERTY_ALIGNMENT = "alignment";

	public final static String[] ALIGNMENT_TEXT = { "Default", "Left", "Center", "Right" };
	public final static String[] ALIGNMENT_CODE = { "default", "left", "center", "right" };

	private final DETableView mTableView;
	private JComboBox<String> mComboBoxAlignment;
	private int mAlignment;

	public DETaskSetTextAlignment(Frame owner, DETableView tableView) {
		this(owner, tableView, null, MultiLineCellRenderer.DEFAULT_ALIGNMENT);
	}

	public DETaskSetTextAlignment(Frame owner, DETableView tableView, int[] columnList, int alignment) {
		super(owner, tableView.getTableModel(), false, columnList);
		mTableView = tableView;
		mAlignment = alignment;
	}

	@Override
	public Properties getPredefinedConfiguration() {
		Properties configuration = super.getPredefinedConfiguration();
		if (configuration != null)
			configuration.setProperty(PROPERTY_ALIGNMENT, ALIGNMENT_CODE[mAlignment]);
		return configuration;
	}

	@Override
	public JPanel createInnerDialogContent() {
		int gap = HiDPIHelper.scale(8);
		double[][] size = { {TableLayout.PREFERRED, gap, TableLayout.PREFERRED}, {TableLayout.PREFERRED, 2*gap} };

		mComboBoxAlignment = new JComboBox<>(ALIGNMENT_TEXT);

		JPanel ip = new JPanel();
		ip.setLayout(new TableLayout(size));
		ip.add(new JLabel("Text alignment:"), "0,0");
		ip.add(mComboBoxAlignment, "2,0");
		return ip;
	}

	@Override
	public Properties getDialogConfiguration() {
		Properties configuration = super.getDialogConfiguration();
		configuration.put(PROPERTY_ALIGNMENT, ALIGNMENT_CODE[mComboBoxAlignment.getSelectedIndex()]);
		return configuration;
	}

	@Override
	public void setDialogConfiguration(Properties configuration) {
		super.setDialogConfiguration(configuration);
		mComboBoxAlignment.setSelectedIndex(findListIndex(configuration.getProperty(PROPERTY_ALIGNMENT), ALIGNMENT_CODE, MultiLineCellRenderer.DEFAULT_ALIGNMENT));
	}

	@Override
	public void setDialogConfigurationToDefault() {
		super.setDialogConfigurationToDefault();
		mComboBoxAlignment.setSelectedIndex(MultiLineCellRenderer.DEFAULT_ALIGNMENT);
	}

	@Override
	public boolean isCompatibleColumn(int column) {
		return getTableModel().getColumnSpecialType(column) == null;
	}

	@Override
	public String getTaskName() {
		return TASK_NAME;
	}

	@Override
	public void runTask(Properties configuration) {
		int[] columnList = getColumnList(configuration);
		int alignment = findListIndex(configuration.getProperty(PROPERTY_ALIGNMENT), ALIGNMENT_CODE, MultiLineCellRenderer.DEFAULT_ALIGNMENT);
		for (int column:columnList)
			mTableView.setTextAlignment(column, alignment);
	}
}
