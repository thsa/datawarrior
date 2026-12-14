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

package com.actelion.research.gui.form;

import com.actelion.research.chem.IDCodeParser;
import com.actelion.research.chem.IDCodeParserWithoutCoordinateInvention;
import com.actelion.research.chem.StereoMolecule;
import com.actelion.research.chem.io.CompoundTableConstants;
import com.actelion.research.datawarrior.fx.CompoundRecordMenuController;
import com.actelion.research.datawarrior.fx.JFXMolViewerPanel;
import com.actelion.research.gui.hidpi.HiDPIHelper;
import com.actelion.research.table.model.CompoundTableModel;
import com.actelion.research.util.ArrayUtils;
import javafx.application.Platform;
import javafx.embed.swing.SwingFXUtils;
import javafx.scene.image.WritableImage;
import org.openmolecules.fx.viewer3d.V3DPopupMenuController;
import org.openmolecules.fx.viewer3d.V3DScene;

import java.awt.*;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.concurrent.CountDownLatch;

public class JStructure3DFormObject extends AbstractFormObject {
	public static final String FORM_OBJECT_TYPE = "structure3D";

	private StereoMolecule mOverlayMol,mCavityMol,mWaterMol,mLigandMol;
	private FormObjectBorder mBorder;

	public JStructure3DFormObject(String key, String type) {
		super(key, type);
		mComponent = new JFXMolViewerPanel(false, V3DScene.CONFORMER_VIEW_MODE & ~V3DScene.SETTING_ALLOW_PHARMACOPHORES) {
			@Override public void paintComponent(Graphics g) {
				super.paintComponent(g);
				if (mBorder != null)
					mBorder.paintBorder(this, g, 0, 0, this.getWidth(), this.getHeight());
			}
		};
		((JFXMolViewerPanel)mComponent).adaptToLookAndFeelChanges();
		}

	@Override
	public void setFont(Font font) {
		if (mBorder != null)
			mBorder.setFont(font);
	}

	@Override
	public void setTitle(String title) {
		mBorder = new FormObjectBorder(title, mComponent.getFont() == null ? new Font(Font.SANS_SERIF, Font.PLAIN, HiDPIHelper.scale(12)) : mComponent.getFont()) {
			@Override
			public boolean isOpaqueTitleBackground() {
				return false;
			}
		};
	}

	public V3DPopupMenuController getPopupMenuController() {
		return ((JFXMolViewerPanel)mComponent).getPopupMenuController();
	}

	public void setPopupMenuController(V3DPopupMenuController controller) {
		((JFXMolViewerPanel)mComponent).setPopupMenuController(controller);
	}

//	public void setReferenceMolecule(StereoMolecule refMol) {
//		((JFXMolViewerPanel)mComponent).setOverlayMolecule(refMol, mCavityMol == null && mWaterMol == null);
//		mOverlayMol = refMol;
//		}
//
//	public void setCavityMolecule(StereoMolecule cavity, StereoMolecule water, StereoMolecule ligand) {
//		((JFXMolViewerPanel)mComponent).setProteinCavity(cavity, water, ligand, true, false);
//		((JFXMolViewerPanel)mComponent).setOverlayMolecule(ligand, false);
//		mCavityMol = cavity;
//		mWaterMol = water;
//		mLigandMol = ligand;
//		}

	private void update() {
		CompoundRecordMenuController controller = (CompoundRecordMenuController)((JFXMolViewerPanel)getComponent()).getPopupMenuController();
		CompoundTableModel tableModel = controller.getTableModel();
		int column3D = tableModel.findColumn(getKey());
		String superposeWhat = tableModel.getColumnProperty(column3D, CompoundTableConstants.cColumnPropertySuperpose);
		boolean isSuperposeRefRow = CompoundTableConstants.cSuperposeValueReferenceRow.equals(superposeWhat);
		String alignString = tableModel.getColumnProperty(column3D, CompoundTableConstants.cColumnPropertySuperposeAlign);
		int alignMethod = CompoundTableConstants.cSuperposeAlignValueShape.equals(alignString) ? CompoundRecordMenuController.ALIGN_BY_SHAPE
				: CompoundTableConstants.cSuperposeAlignValueMCS.equals(alignString) ? CompoundRecordMenuController.ALIGN_BY_MCS : CompoundRecordMenuController.ALIGN_DONT_NONE;
		int superposeColumn = tableModel.findColumn(superposeWhat);
		int cavityColumn = tableModel.findColumn(tableModel.getColumnProperty(column3D, CompoundTableConstants.cColumnPropertyProteinCavityColumn));
		int waterColumn = tableModel.findColumn(tableModel.getColumnProperty(column3D, CompoundTableConstants.cColumnPropertyCavityWaterColumn));
		controller.setParentRecord(tableModel.getActiveRow());
		controller.update3DView(isSuperposeRefRow, alignMethod, superposeColumn, cavityColumn, waterColumn);
		}

	@Override
	public Object getData() {
		ArrayList<StereoMolecule> molList = ((JFXMolViewerPanel)mComponent).getMolecules(null);
		return (molList.isEmpty()) ? null : molList.get(0);
		}

	@Override
	public void setData(Object data) {
		update();
	}

//	@Override
//	public void setData(Object data) {
//		if (data == null) {
//			((JFXMolViewerPanel)mComponent).clear();
//			}
//		else if (data instanceof StereoMolecule) {
//			((JFXMolViewerPanel)mComponent).clear();
//			((JFXMolViewerPanel)mComponent).addMolecule((StereoMolecule)data, null, null);
//			if (mCavityMol == null && mWaterMol == null)
//				((JFXMolViewerPanel)mComponent).optimizeView();
//			}
//		else if (data instanceof String) {
//			((JFXMolViewerPanel)mComponent).clear();
//
//			byte[] idcode = ((String)data).getBytes();
//			int index = ArrayUtils.indexOf(idcode, (byte)9);
//
//			if (index != -1 && idcode.length > index+2) {
//				StereoMolecule mol = new IDCodeParserWithoutCoordinateInvention().getCompactMolecule(idcode, idcode, 0, index+1);
//				index = ArrayUtils.indexOf(idcode, (byte)32, index+1);
//				if (index == -1) {
//					((JFXMolViewerPanel)mComponent).addMolecule(mol, null, null);
//					}
//				else {
//					int count = 2;
//					for (int i=index+1; i<idcode.length; i++)
//						if (idcode[i] == (byte)32)
//							count++;
//
//					Point3D cor = new Point3D(0,0,0);
//					for (int i=0; i<count; i++) {
//						javafx.scene.paint.Color color = javafx.scene.paint.Color.hsb(360f * i / count, 0.75, 0.6);
//						((JFXMolViewerPanel)mComponent).addMolecule(mol, color, cor);
//						mol = new IDCodeParserWithoutCoordinateInvention().getCompactMolecule(idcode, idcode, 0, index+1);
//						index = ArrayUtils.indexOf(idcode, (byte)32, index+1);
//						}
//					}
//				if (mCavityMol == null && mWaterMol == null)
//					((JFXMolViewerPanel)mComponent).optimizeView();
//				}
//			}
//		}

    @Override
	public int getDefaultRelativeHeight() {
		return 4;
		}

    @Override
	public void printContent(Graphics2D g2D, Rectangle2D.Double r, float scale, Object data, boolean isMultipleRows) {
	    if (data != null && r.width > 1 && r.height > 1) {
		    StereoMolecule[] mols = null;
		    if (data instanceof StereoMolecule) {
		    	mols = new StereoMolecule[1];
		        mols[0] = (StereoMolecule)data;
		    	}
		    else if (data instanceof String) {
				String idcode = ((String)data);
				int index = ((String)data).indexOf('\t');
				String coords = (index == -1) ? null : idcode.substring(index+1);

			    if (index == -1) {
				    mols = new StereoMolecule[1];
				    mols[0] = new IDCodeParser().getCompactMolecule(idcode, null);
				    }
				else {
				    byte[] bytes = idcode.getBytes();
				    int count = 1;
				    for (int i=index+1; i<bytes.length; i++)
					    if (bytes[i] == 32)
						    count++;
				    mols = new StereoMolecule[count];
				    for (int i=0; i<count; i++) {
					    mols[i] = new IDCodeParserWithoutCoordinateInvention().getCompactMolecule(bytes, bytes, 0, index+1);
					    index = ArrayUtils.indexOf(bytes, (byte)32, index+1);
					    }
				    }
		    	}

		    if (mols != null) {
				JFXMolViewerPanel fxp = new JFXMolViewerPanel(false, (int)(4*r.width), (int)(4*r.height), V3DScene.CONFORMER_EDIT_MODE);
			    fxp.waitForCompleteConstruction();
				fxp.setBackground(Color.WHITE);
			    if (mCavityMol != null || mWaterMol != null)
				    fxp.setProteinCavity(mCavityMol, mWaterMol, mLigandMol, false, false);
			    if (mOverlayMol != null)
				    fxp.setOverlayMolecule(mOverlayMol, false);

			    final CountDownLatch latch = new CountDownLatch(1);
			    final StereoMolecule[] mols_ = mols;
			    Platform.runLater(() -> {
				    fxp.updateConformers(mols_, null);
				    latch.countDown();
			    } );
			    try { latch.await(); } catch (InterruptedException ie) {}

				fxp.getV3DScene().getWorld().setTransform(((JFXMolViewerPanel)mComponent).getV3DScene().getWorld().getRotation());
				WritableImage image = fxp.getContentImage();
				if (image != null)
					g2D.drawImage(SwingFXUtils.fromFXImage(image, null), (int)(r.x), (int)(r.y),
							(int)(r.x+r.width), (int)(r.y+r.height), 0, 0, (int)(4*r.width), (int)(4*r.height), null);
		    	}
	    	}
		}
	}
