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

import com.actelion.research.util.BrowserControl;

import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.net.URI;

/**
 * Opens the target of a link cell: a web address in the browser (as before), a local or network
 * file path or a file: URL with the program, which the operating system associates with the file.
 */
public class DELinkOpener {
	/**
	 * @param link
	 * @return the file, if link is a local or network file path or a file: URL, otherwise null
	 */
	public static File getLocalFile(String link) {
		if (link == null)
			return null;

		String s = link.trim();
		if (s.regionMatches(true, 0, "file:", 0, 5)) {
			try {
				return new File(new URI(s));
				}
			catch (Exception e) {	// e.g. file:///C:\path with spaces
				return new File(s.substring(5).replaceFirst("^/+(?=[A-Za-z]:)", ""));
				}
			}

		if (s.matches("^[A-Za-z]:[\\\\/].*")	// Windows drive path
		 || s.startsWith("\\\\")					// Windows network path
		 || (s.startsWith("/") && !s.startsWith("//")))	// absolute Unix path
			return new File(s);

		return null;
		}

	public static boolean qualifiesAsLink(String s, boolean checkForFileExistance) {
		if (s.startsWith("http://") || s.startsWith("https://"))
			return true;

		File file = getLocalFile(s);
		if (file == null)
			return false;

		return !checkForFileExistance || file.exists();
	}

	/**
	 * Opens a file path with the program associated by the operating system
	 * and anything else with the web browser.
	 * @param parent for an error message
	 * @param link
	 */
	public static void open(Component parent, String link) {
		File file = getLocalFile(link);
		if (file == null) {
			BrowserControl.displayURL(link);
			return;
			}

		if (!file.exists()) {
			JOptionPane.showMessageDialog(parent, "File not found:\n"+file.getPath(), "Open File", JOptionPane.ERROR_MESSAGE);
			return;
			}

		new Thread(() -> {	// opening a file on a network drive may take a while
			try {
				Desktop.getDesktop().open(file);
				}
			catch (Exception e) {
				SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(parent,
						"Could not open file:\n"+file.getPath()+"\n"+e.getMessage(), "Open File", JOptionPane.ERROR_MESSAGE));
				}
			}).start();
		}
	}
