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

package com.actelion.research.datawarrior.task.chem;

import com.actelion.research.chem.*;
import com.actelion.research.chem.conf.HydrogenAssembler;
import com.actelion.research.chem.docking.DockingEngine;
import com.actelion.research.chem.docking.DockingFailedException;
import com.actelion.research.chem.io.CompoundTableConstants;
import com.actelion.research.datawarrior.DEFrame;
import com.actelion.research.datawarrior.fx.EditableLargeMolMenuController;
import com.actelion.research.datawarrior.fx.JFXMolViewerPanel;
import com.actelion.research.gui.hidpi.HiDPIHelper;
import com.actelion.research.table.model.CompoundRecord;
import com.actelion.research.util.DoubleFormat;
import info.clearthought.layout.TableLayout;
import org.openmolecules.chem.conf.gen.ConformerGenerator;
import org.openmolecules.fx.viewer3d.V3DMolecule;
import org.openmolecules.fx.viewer3d.V3DScene;

import javax.swing.*;
import java.awt.*;
import java.util.List;
import java.util.Properties;

public class DETaskDockIntoProteinCavity extends DETaskAbstractFromStructure {
	public static final String TASK_NAME = "Dock Into Protein Cavity";

	private static final int MAX_POSE_COUNT = 1;	// Typically, this should be 1

	private static final String[] COLUMN_TITLE = {"ChemPLP Docking Score", "Docked Structure", "Docking Pose"};
	private static final int SCORE_COLUMN = 0;
	private static final int POSE_COLUMN = 1;
	private static final int COORDS_COLUMN = 2;

	private static final String PROPERTY_LIGAND = "ligand";
	private static final String PROPERTY_CAVITY = "cavity";
	private static final String PROPERTY_PROTONATE = "protonate";

	private JFXMolViewerPanel mConformerPanel;
	private JCheckBox mCheckBoxProtonate;
	private boolean mProtonateFragment;
	private DockingEngine[] mDockingEngine;

	public DETaskDockIntoProteinCavity(DEFrame parent) {
		super(parent, DESCRIPTOR_NONE, false, true);
	}

	@Override
	protected int getNewColumnCount() {
		return 3*MAX_POSE_COUNT;
		}

	@Override
	protected String getNewColumnName(int column) {
		return MAX_POSE_COUNT == 1 ? COLUMN_TITLE[column] : COLUMN_TITLE[column % 3]+" "+(1 + column / 3);
		}

	@Override
	public boolean hasExtendedDialogContent() {
		return true;
	}

	@Override
	public JPanel getExtendedDialogContent() {
		int gap = HiDPIHelper.scale(8);
		double[][] size = { {TableLayout.PREFERRED, TableLayout.FILL},
				{TableLayout.PREFERRED, 2*gap, TableLayout.PREFERRED, gap, TableLayout.PREFERRED, TableLayout.FILL} };

		mCheckBoxProtonate = new JCheckBox("Use likely ligand protonation states");

		mConformerPanel = new JFXMolViewerPanel(false, V3DScene.CONFORMER_EDIT_MODE);
		mConformerPanel.setPopupMenuController(new EditableLargeMolMenuController(mConformerPanel));
		mConformerPanel.adaptToLookAndFeelChanges();
		mConformerPanel.setPreferredSize(new Dimension(HiDPIHelper.scale(320), HiDPIHelper.scale(240)));

		JPanel ep = new JPanel();
		ep.setLayout(new TableLayout(size));
		ep.add(mCheckBoxProtonate, "0,0");
		ep.add(new JLabel("Protein cavity with natural ligand"), "0,2");

		ep.add(mConformerPanel, "0,4,1,5");
		return ep;
		}

	@Override
	public String getTaskName() {
		return TASK_NAME;
		}

	@Override
	public String getHelpURL() {
		return "/html/help/conformers.html#Docking";
		}

	@Override
	public Properties getDialogConfiguration() {
		Properties configuration = super.getDialogConfiguration();
		configuration.setProperty(PROPERTY_PROTONATE, mCheckBoxProtonate.isSelected() ? "true" : "false");
		List<StereoMolecule> protein = mConformerPanel.getMolecules(V3DMolecule.MoleculeRole.MACROMOLECULE);
		if (protein.size() == 1) {
			Canonizer canonizer = new Canonizer(protein.get(0));
			configuration.setProperty(PROPERTY_CAVITY, canonizer.getIDCode() + " " + canonizer.getEncodedCoordinates());
			}
		List<StereoMolecule> ligand = mConformerPanel.getMolecules(V3DMolecule.MoleculeRole.LIGAND);
		if (ligand.size() == 1) {
			Canonizer canonizer = new Canonizer(ligand.get(0));
			configuration.setProperty(PROPERTY_LIGAND, canonizer.getIDCode() + " " + canonizer.getEncodedCoordinates());
			}
		return configuration;
		}

	@Override
	public void setDialogConfiguration(Properties configuration) {
		super.setDialogConfiguration(configuration);
		mCheckBoxProtonate.setSelected("true".equals(configuration.getProperty(PROPERTY_PROTONATE)));
		// $$CAVITY$$ and $$LIGAND$$ are allowed placeholders in macro files to be replaced by external processes!
		String cavityIDCode = configuration.getProperty(PROPERTY_CAVITY);
		StereoMolecule cavity = (cavityIDCode == null || cavityIDCode.equals("$$CAVITY$$")) ? null : new IDCodeParserWithoutCoordinateInvention().getCompactMolecule(cavityIDCode);
		String ligandIDCode = configuration.getProperty(PROPERTY_LIGAND);
		StereoMolecule ligand = (ligandIDCode == null || ligandIDCode.equals("$$LIGAND$$")) ? null : new IDCodeParserWithoutCoordinateInvention().getCompactMolecule(ligandIDCode);
		if (cavity != null) {
			mConformerPanel.setProteinCavity(cavity, null, ligand, true, false);
			if (ligand != null)
				mConformerPanel.setOverlayMolecule(ligand, false);
			}
		}

	@Override
	public void setDialogConfigurationToDefault() {
		super.setDialogConfigurationToDefault();
		mCheckBoxProtonate.setSelected(true);
		}

	@Override
	public boolean isConfigurationValid(Properties configuration, boolean isLive) {
		if (configuration.getProperty(PROPERTY_CAVITY) == null) {
			showErrorMessage("No protein or too many protein structures.");
			return false;
			}
		if (configuration.getProperty(PROPERTY_LIGAND) == null) {
			showErrorMessage("No ligand or too many ligand structures.");
			return false;
			}
		return super.isConfigurationValid(configuration, isLive);
		}

	@Override
	protected void setNewColumnProperties(int firstNewColumn) {
		for (int i=0; i<MAX_POSE_COUNT; i++) {
			getTableModel().setColumnProperty(firstNewColumn + POSE_COLUMN,
					CompoundTableConstants.cColumnPropertySpecialType, CompoundTableConstants.cColumnTypeIDCode);
			getTableModel().setColumnProperty(firstNewColumn + COORDS_COLUMN,
					CompoundTableConstants.cColumnPropertySpecialType, CompoundTableConstants.cColumnType3DCoordinates);
			getTableModel().setColumnProperty(firstNewColumn + COORDS_COLUMN,
					CompoundTableConstants.cColumnPropertyParentColumn, getTableModel().getColumnTitleNoAlias(firstNewColumn + POSE_COLUMN));
			getTableModel().setColumnProperty(firstNewColumn + COORDS_COLUMN,
					CompoundTableConstants.cColumnPropertyProteinCavity, getTaskConfiguration().getProperty(PROPERTY_CAVITY));
			getTableModel().setColumnProperty(firstNewColumn + COORDS_COLUMN,
					CompoundTableConstants.cColumnPropertyNaturalLigand, getTaskConfiguration().getProperty(PROPERTY_LIGAND));

			firstNewColumn += 3;
			}
		}

	@Override
	protected boolean preprocessRows(Properties configuration) {
		if (!super.preprocessRows(configuration))
			return false;

		startProgress("Preparing protein...", 0, 0);

		StereoMolecule protein = new IDCodeParserWithoutCoordinateInvention().getCompactMolecule(configuration.getProperty(PROPERTY_CAVITY));
		assignLikelyProtonationStates(protein);
		new HydrogenAssembler(protein).addImplicitHydrogens();

		StereoMolecule ligand = new IDCodeParserWithoutCoordinateInvention().getCompactMolecule(configuration.getProperty(PROPERTY_LIGAND));
		assignLikelyProtonationStates(ligand);
		new HydrogenAssembler(ligand).addImplicitHydrogens();

		int threadCount = Runtime.getRuntime().availableProcessors();
		mDockingEngine = new DockingEngine[threadCount];
		try {
			for (int i=0; i<threadCount; i++)
				mDockingEngine[i] = new DockingEngine(protein, ligand);
			}
		catch (DockingFailedException dfe) {
			showErrorMessage(dfe.getMessage());
			return false;
			}

		mProtonateFragment = "true".equals(configuration.getProperty(PROPERTY_PROTONATE));

		return true;
		}

	@Override
	public void processRow(int row, int firstNewColumn, StereoMolecule containerMol, int threadIndex) {
		CompoundRecord record = getTableModel().getTotalRecord(row);
		byte[] idcode = (byte[])record.getData(getChemistryColumn());
		if (idcode != null) {
			StereoMolecule query = getChemicalStructure(row, containerMol);
			if (query != null) {
				handleMolecule(query);

				try {
					if (MAX_POSE_COUNT == 1) {
						DockingEngine.DockingResult dockingResult = mDockingEngine[threadIndex].dockMolecule(query);
						StereoMolecule pose = dockingResult.getPose();

						Canonizer canonizer = new Canonizer(pose);
						getTableModel().setTotalValueAt(canonizer.getIDCode(), row, firstNewColumn+POSE_COLUMN);
						getTableModel().setTotalValueAt(canonizer.getEncodedCoordinates(), row, firstNewColumn+COORDS_COLUMN);
						getTableModel().setTotalValueAt(DoubleFormat.toString(dockingResult.getScore()), row, firstNewColumn+SCORE_COLUMN);
						}
					else {
						DockingEngine.DockingResult[] dockingResult = mDockingEngine[threadIndex].dockMolecule(query, MAX_POSE_COUNT);
						for (int i=0; i<dockingResult.length; i++) {
							StereoMolecule pose = dockingResult[i].getPose();

							Canonizer canonizer = new Canonizer(pose);
							getTableModel().setTotalValueAt(canonizer.getIDCode(), row, firstNewColumn+POSE_COLUMN);
							getTableModel().setTotalValueAt(canonizer.getEncodedCoordinates(), row, firstNewColumn+COORDS_COLUMN);
							getTableModel().setTotalValueAt(DoubleFormat.toString(dockingResult[i].getScore()), row, firstNewColumn+SCORE_COLUMN);

							firstNewColumn += 3;
							}
						}
					}
				catch (DockingFailedException dfe) {
					System.out.println(dfe.getMessage());
					dfe.printStackTrace();
					}
				}
			}
		}

	private void handleMolecule(StereoMolecule mol) {
		mol.stripSmallFragments();
		if (mProtonateFragment) {
			MoleculeNeutralizer.neutralizeChargedMolecule(mol);
			assignLikelyProtonationStates(mol);
			}

		ConformerGenerator.addHydrogenAtoms(mol);
		}

	public static void assignLikelyProtonationStates(StereoMolecule mol) {
		mol.ensureHelperArrays(Molecule.cHelperRings);
		for (int atom=0; atom<mol.getAtoms(); atom++) {
			if (AtomFunctionAnalyzer.isBasicNitrogen(mol, atom))
				mol.setAtomCharge(atom, +1);
			else if (AtomFunctionAnalyzer.isAcidicOxygen(mol, atom))
				mol.setAtomCharge(atom, -1);
			}
		}
	}
