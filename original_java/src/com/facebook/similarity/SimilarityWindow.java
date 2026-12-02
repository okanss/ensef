package com.facebook.similarity;

import java.awt.EventQueue;

import javax.swing.JFrame;

import java.awt.BorderLayout;

import javax.swing.JButton;

import java.awt.event.ActionListener;
import java.awt.event.ActionEvent;
import java.sql.SQLException;

import javax.swing.JLabel;

import java.awt.Color;

import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTextField;

import com.hp.hpl.jena.rdf.model.RDFNode;

import java.awt.FlowLayout;
import javax.swing.SwingConstants;
import java.awt.Font;

public class SimilarityWindow {

	private JFrame frame;
	private JTextField personPreferenceValue;

	/**
	 * Launch the application.
	 * @wbp.parser.entryPoint
	 */
	public static void main(String[] args) {
		EventQueue.invokeLater(new Runnable() {
			public void run() {
				try {
					SimilarityWindow window = new SimilarityWindow();
					window.frame.setVisible(true);
				} catch (Exception e) {
					e.printStackTrace();
				}
}
		});
	}

	/**
	 * Create the application.
	 * @wbp.parser.entryPoint
	 */
	public SimilarityWindow() {
		initialize();
	}

	/**
	 * Initialize the contents of the frame.
	 * @wbp.parser.entryPoint
	 */
	private void initialize() {
		frame = new JFrame();
		frame.setBounds(100, 100, 1252, 529);
		frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
	
		final JTextField personValue = new JTextField(12);
		personValue.setBounds(216, 36, 102, 20);
		
		
		final JLabel lblErrorlabel = new JLabel("ErrorLabel");
		lblErrorlabel.setForeground(Color.RED);
		frame.getContentPane().add(lblErrorlabel, BorderLayout.SOUTH);
		
		JPanel panel = new JPanel();
		frame.getContentPane().add(panel, BorderLayout.CENTER);
		panel.setLayout(null);
		
		JPanel panel_1 = new JPanel();
		panel_1.setBounds(783, 200, 400, 251);
		panel.add(panel_1);
		panel_1.setLayout(null);
		panel_1.add(personValue);
		
		JButton btnPrfrnc10UserSimilarity = new JButton("Most Preferenced User Similarity");
		btnPrfrnc10UserSimilarity.setBounds(181, 67, 187, 23);
		panel_1.add(btnPrfrnc10UserSimilarity);
		btnPrfrnc10UserSimilarity.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				try {
					long startTime = System.currentTimeMillis();
					SimilarityCalculation simCal = new SimilarityCalculation("facebookdb_new");
					simCal.calculateSimilarityPreferencedUser(Integer.parseInt(personValue.getText()));
					lblErrorlabel.setText("User Calculation is ended.");
					long stopTime = System.currentTimeMillis();
				    long elapsedTime = stopTime - startTime;
				    System.out.println("Elapsed Time for Preferenced User Similarity :"+ elapsedTime);
				} catch (ClassNotFoundException e1) {
					e1.printStackTrace();
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (Exception e1) {
					e1.printStackTrace();
				}
			}
		});
		JButton btnPplr10UserSimilarity = new JButton("Popular User Similarity");
		btnPplr10UserSimilarity.setBounds(181, 122, 187, 23);
		panel_1.add(btnPplr10UserSimilarity);
		btnPplr10UserSimilarity.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				try {
					long startTime = System.currentTimeMillis();
					SimilarityCalculation simCal = new SimilarityCalculation("facebookdb");
					simCal.calculateSimilarityPopularUser(Integer.parseInt(personValue.getText()));
					lblErrorlabel.setText("Popular user Calculation is ended.");
					long stopTime = System.currentTimeMillis();
				    long elapsedTime = stopTime - startTime;
				    System.out.println(elapsedTime);
				} catch (ClassNotFoundException e1) {
					e1.printStackTrace();
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (Exception e1) {
					e1.printStackTrace();
				}
			}
		});
		
		
		JLabel personLabel = new JLabel("Enter the number of person in Similarity :");
		personLabel.setBounds(10, 39, 196, 14);
		panel_1.add(personLabel);
		
		JButton btnRndmUserSimilarity = new JButton("Random User Similarity");
		btnRndmUserSimilarity.setBounds(181, 96, 187, 23);
		panel_1.add(btnRndmUserSimilarity);
		
		JLabel label = new JLabel("ErrorLabel");
		label.setBackground(Color.DARK_GRAY);
		label.setBounds(22, 204, 357, 23);
		panel_1.add(label);
		label.setForeground(Color.RED);
		JButton btMiddlePoints = new JButton("Calculate Most Preferenced Similarity with Middle Values");
		btMiddlePoints.setBounds(181, 149, 187, 52);
		panel_1.add(btMiddlePoints);
		
		JLabel lblSimilarityWithRestrictions = new JLabel("Similarity with Restrictions");
		lblSimilarityWithRestrictions.setFont(new Font("Franklin Gothic Medium", Font.PLAIN, 14));
		lblSimilarityWithRestrictions.setHorizontalAlignment(SwingConstants.CENTER);
		lblSimilarityWithRestrictions.setBounds(85, 0, 204, 28);
		panel_1.add(lblSimilarityWithRestrictions);
		
		JButton btnPurgeSimilarityValues = new JButton("Purge Similarity Values More than 1");
		btnPurgeSimilarityValues.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				SimilarityCalculation simCal;
				try {
					simCal = new SimilarityCalculation();
					simCal.purgeSimilarityValuesMoreThanOne();
				} catch (SQLException e) {
					// TODO Auto-generated catch block
					e.printStackTrace();
				} catch (Exception e) {
					// TODO Auto-generated catch block
					e.printStackTrace();
				}
				
			}
		});
		btnPurgeSimilarityValues.setBounds(10, 67, 161, 94);
		panel_1.add(btnPurgeSimilarityValues);
		btMiddlePoints.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					long startTime = System.currentTimeMillis();
					SimilarityCalculation simCal = new SimilarityCalculation("facebookdb_new");
					simCal.calculateSimilarityPreferencedUser(Integer.parseInt(personValue.getText()));
					lblErrorlabel.setText("User Calculation is ended.");
					long stopTime = System.currentTimeMillis();
				    long elapsedTime = stopTime - startTime;
				    System.out.println("Elapsed Time for Preferenced User Similarity :"+ elapsedTime);
				} catch (ClassNotFoundException e1) {
					e1.printStackTrace();
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (Exception e1) {
					e1.printStackTrace();
				}
			}
		});
		
		JPanel panel_2 = new JPanel();
		panel_2.setBounds(461, 381, 312, 70);
		panel.add(panel_2);
		
		JButton btnNewButton = new JButton("Calculate Pearson Correlation");
		panel_2.add(btnNewButton);
		
		JPanel panel_3 = new JPanel();
		panel_3.setBounds(23, 200, 428, 251);
		panel.add(panel_3);
		panel_3.setLayout(null);
		
		JLabel lblBasicPage = new JLabel("Basic & Page Similarity");
		lblBasicPage.setBounds(11, 8, 137, 16);
		lblBasicPage.setHorizontalAlignment(SwingConstants.CENTER);
		lblBasicPage.setFont(new Font("Franklin Gothic Medium", Font.PLAIN, 14));
		panel_3.add(lblBasicPage);
		JButton btBasicSimilarity = new JButton("Calculate Basic Similarity Based on only interests");
		btBasicSimilarity.setBounds(165, 93, 253, 57);
		panel_3.add(btBasicSimilarity);
		JButton btBasicSimilarity2 = new JButton("Calculate Basic Similarity with no precaution");
		btBasicSimilarity2.setBounds(165, 46, 253, 36);
		panel_3.add(btBasicSimilarity2);
		btBasicSimilarity2.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					long startTime = System.currentTimeMillis();
					SimilarityCalculation simCal = new SimilarityCalculation();
					simCal.calculateBasicSimilarityWithNoPreChecking();
					lblErrorlabel.setText("Basic Calculation is ended.");
					long stopTime = System.currentTimeMillis();
				    long elapsedTime = stopTime - startTime;
				    System.out.println("Elapsed Time for Basic User Similarity :"+ elapsedTime);
				} catch (ClassNotFoundException e1) {
					e1.printStackTrace();
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (Exception e1) {
					e1.printStackTrace();
				}
			}
		});
		JButton btAllBasicSimilarity = new JButton("Calculate All Basic Similarity");
		btAllBasicSimilarity.setBounds(165, 161, 253, 79);
		panel_3.add(btAllBasicSimilarity);
		btAllBasicSimilarity.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					long startTime = System.currentTimeMillis();
					SimilarityCalculation simCal = new SimilarityCalculation();
					simCal.calculateBasicSimilarityWithQuery();
					lblErrorlabel.setText("Basic Calculation is ended.");
					long stopTime = System.currentTimeMillis();
				    long elapsedTime = stopTime - startTime;
				    System.out.println("Elapsed Time for Basic User Similarity :"+ elapsedTime);
				} catch (ClassNotFoundException e1) {
					e1.printStackTrace();
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (Exception e1) {
					e1.printStackTrace();
				}
			}
		});
		
		JButton btnCalculatePageSimilarity = new JButton("Calculate Page Similarity");
		btnCalculatePageSimilarity.setBounds(14, 156, 146, 23);
		panel_3.add(btnCalculatePageSimilarity);
		btnCalculatePageSimilarity.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					long startTime = System.currentTimeMillis();
					SimilarityCalculation simCal = new SimilarityCalculation();
					simCal.calculatePageSimilarity();
					lblErrorlabel.setText("Page Calculation is ended.");
					long stopTime = System.currentTimeMillis();
				    long elapsedTime = stopTime - startTime;
				    System.out.println("Elapsed Time for Page User Similarity :"+ elapsedTime);
				} catch (ClassNotFoundException e1) {
					e1.printStackTrace();
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (Exception e1) {
					e1.printStackTrace();
				}
			}
		});
		JButton btAllPageSimilarity = new JButton("Calculate All Page Similarity");
		btAllPageSimilarity.setBounds(11, 183, 149, 57);
		panel_3.add(btAllPageSimilarity);
		
		JPanel panel_4 = new JPanel();
		panel_4.setBounds(461, 200, 312, 151);
		panel.add(panel_4);
		
		JLabel lblStatisticsCheck = new JLabel("Statistics & Check");
		lblStatisticsCheck.setHorizontalAlignment(SwingConstants.CENTER);
		lblStatisticsCheck.setFont(new Font("Franklin Gothic Medium", Font.PLAIN, 14));
		panel_4.add(lblStatisticsCheck);
		
		JButton btnStatisticsPreferencePersonRatio = new JButton("Statistics for Preference Person Ratio");
		panel_4.add(btnStatisticsPreferencePersonRatio);
		btnStatisticsPreferencePersonRatio.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				try {
					long startTime = System.currentTimeMillis();
					SimilarityCalculation simCal = new SimilarityCalculation("facebookdb_new");
					simCal.createStatisticsForPreferencePersonRatio();;
					lblErrorlabel.setText("Creating of Statistics is ended.");
					long stopTime = System.currentTimeMillis();
				    long elapsedTime = stopTime - startTime;
				    System.out.println("Elapsed Time for creating user-item matrix :"+ elapsedTime);
				} catch (ClassNotFoundException e1) {
					e1.printStackTrace();
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (Exception e1) {
					e1.printStackTrace();
				}
			}
		});
		JButton btnCreateUserItemMatrix = new JButton("Create User-Item Matrix With Limit");
		panel_4.add(btnCreateUserItemMatrix);
		
		JButton btnCheckAllPreference = new JButton("Check All Preference Connections");
		btnCheckAllPreference.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					SimilarityCalculation simCal = new SimilarityCalculation();
					simCal.checkAllPreferencesConnection();
					lblErrorlabel.setText("Ratio Calculated");
				} catch (SQLException e) {
					//e.printStackTrace();
				} catch (Exception e) {
					//e.printStackTrace();
				}
			}
		});
		panel_4.add(btnCheckAllPreference);
		
		JButton btnCheckPreferenceConnection = new JButton("Check Preference Connection");
		panel_4.add(btnCheckPreferenceConnection);
		
		JButton btnNewButton_1 = new JButton("Correct Path Errors");
		panel_4.add(btnNewButton_1);
		btnNewButton_1.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					SimilarityCalculation simCal = new SimilarityCalculation();
					simCal.correctPathError();
					lblErrorlabel.setText("Errors Fixed");
				} catch (SQLException e) {
					// TODO Auto-generated catch block
					e.printStackTrace();
				} catch (Exception e) {
					// TODO Auto-generated catch block
					e.printStackTrace();
				}
				
			}
		});
		btnCheckPreferenceConnection.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				try {
					SimilarityCalculation simCal = new SimilarityCalculation();
					if(simCal.checkPreferencesConnection("http://schema.org/ComputerStore", "http://schema.org/Canal"))
						lblErrorlabel.setText("Preferences are connected.");
					else
						lblErrorlabel.setText("Preferences are not connected.");
				} catch (SQLException e1) {
					// TODO Auto-generated catch block
					e1.printStackTrace();
				} catch (Exception e1) {
					// TODO Auto-generated catch block
					e1.printStackTrace();
				}
			}
		});
		
		JPanel panel_5 = new JPanel();
		panel_5.setBounds(23, 80, 1151, 109);
		panel.add(panel_5);
		panel_5.setLayout(null);
		
		JLabel lblEnterTheNumber = new JLabel("Enter the number of person of Preference Preferred By :");
		lblEnterTheNumber.setBounds(114, 9, 273, 14);
		panel_5.add(lblEnterTheNumber);
		
		personPreferenceValue = new JTextField(12);
		personPreferenceValue.setBounds(392, 6, 102, 20);
		panel_5.add(personPreferenceValue);
		JButton btnCalculatePreferencePerPerson = new JButton("Calculate Similarities Based on Preferences Preferred More Than Input");
		btnCalculatePreferencePerPerson.setBounds(499, 5, 369, 23);
		panel_5.add(btnCalculatePreferencePerPerson);
		
		JButton btnCheckPreferenceSimilarity = new JButton("Check Preference Similarity");
		btnCheckPreferenceSimilarity.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				try {
					SimilarityCalculation simCal = new SimilarityCalculation();
					String pref1 = "http://purl.org/ontology/similarity/PreferenceSimilarityOfhttp://dbpedia.org/resource/Tom_Waits";
					String pref2 = "http://dbpedia.org/resource/Tim_Tolkien";
					double[] similarity = simCal.getCosinusSimilarityWithQuery(simCal.model.getResource(pref1),simCal.model.getResource(pref2) );
					lblErrorlabel.setText("sim Value is "+similarity[0]);
				} catch (ClassNotFoundException ec) {
					ec.printStackTrace();
				} catch (SQLException ec) {	
					ec.printStackTrace();
				} catch (Exception ec) {
					ec.printStackTrace();
				}
			}
		});
		btnCheckPreferenceSimilarity.setBounds(499, 32, 163, 23);
		panel_5.add(btnCheckPreferenceSimilarity);
		
		JButton btnCheckSemanticSimilarity = new JButton("Check Semantic Similarity");
		btnCheckSemanticSimilarity.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					SimilarityCalculation simCal = new SimilarityCalculation();
					String person1 = "http://semantic.ege.edu.tr/Ontology/socialike.owl/0 /*REDACTED_ID*/";
					String person2 = "http://semantic.ege.edu.tr/Ontology/socialike.owl/0 /*REDACTED_ID*/";
					double similarity = simCal.calculatePersonalSimilaritySaveOptionWithMetaAndQueryConnectionChecking(person1,person2);
					lblErrorlabel.setText("Calculation is ended. Similarity is "+similarity);
				} catch (ClassNotFoundException e) {
					e.printStackTrace();
				} catch (SQLException e) {
					e.printStackTrace();
				} catch (Exception e) {
					e.printStackTrace();
				}
			}
		});
		btnCheckSemanticSimilarity.setBounds(499, 59, 163, 23);
		panel_5.add(btnCheckSemanticSimilarity);
		
		JPanel panel_6 = new JPanel();
		panel_6.setBounds(23, 5, 1151, 70);
		panel.add(panel_6);
		
		JButton ontSimilarity = new JButton("Calculate OntologyBased Similarity");
		panel_6.add(ontSimilarity);
		ontSimilarity.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					SimilarityCalculation simCal = new SimilarityCalculation();
					simCal.calculateSimilarity();
					lblErrorlabel.setText("Calculation is ended.");
				} catch (ClassNotFoundException e) {
					e.printStackTrace();
				} catch (SQLException e) {
					e.printStackTrace();
				} catch (Exception e) {
					e.printStackTrace();
				}
			}
		});
		
		JButton btnTryWith = new JButton("Try with 2 Popular and Save");
		panel_6.add(btnTryWith);
		btnTryWith.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				SimilarityCalculation simCal;
				try {
					simCal = new SimilarityCalculation();
					simCal.testSimilaritySaveOption("0 /*REDACTED_ID*/","0 /*REDACTED_ID*/");
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (Exception e1) {
					e1.printStackTrace();
				}
				lblErrorlabel.setText("Test is ended.");
			}
		});
		
		JButton btnTryWith_1 = new JButton("Try with 2 Popular and Save Meta and Preference Similarities");
		panel_6.add(btnTryWith_1);
		btnTryWith_1.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				SimilarityCalculation simCal;
				try {
					simCal = new SimilarityCalculation();
					simCal.testSimilaritySaveOptionWithMeta("0 /*REDACTED_ID*/","0 /*REDACTED_ID*/");
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (Exception e1) {
					e1.printStackTrace();
				}
				lblErrorlabel.setText("Test is ended.");
			}
		});
		
		JButton btnCalculateOntologybasedSimilarity = new JButton("Calculate OntologyBased Similarity with Calculation");
		panel_6.add(btnCalculateOntologybasedSimilarity);
		btnCalculateOntologybasedSimilarity.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				try {
					SimilarityCalculation simCal = new SimilarityCalculation();
					simCal.calculateSimilarityWithPreCalculation();
					lblErrorlabel.setText("Calculation is ended.");
				} catch (ClassNotFoundException e1) {
					e1.printStackTrace();
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (Exception e1) {
					e1.printStackTrace();
				}
			}
		});
		JButton btnFixPreferenceTable = new JButton("Fix Preference Table");
		panel_6.add(btnFixPreferenceTable);
		
		JButton btnTryWithTwo = new JButton("Try with two popular");
		panel_6.add(btnTryWithTwo);
		btnTryWithTwo.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				SimilarityCalculation simCal;
				try {
					simCal = new SimilarityCalculation();
					simCal.testSimilarity("0 /*REDACTED_ID*/","0 /*REDACTED_ID*/");
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (Exception e1) {
					e1.printStackTrace();
				}
				lblErrorlabel.setText("Test is ended.");
			}
		});
		btnFixPreferenceTable.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				try {
					FixPreferenceTable fixTable = new FixPreferenceTable();
					fixTable.clearTable();
					lblErrorlabel.setText("Table is fixed.");
				} catch (ClassNotFoundException e1) {
					e1.printStackTrace();
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (Exception e1) {
					e1.printStackTrace();
				}
			}
		});
		btnCalculatePreferencePerPerson.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				try {
					long startTime = System.currentTimeMillis();
					SimilarityCalculation simCal = new SimilarityCalculation();
					simCal.calculateSimilarityPreferencedUserwithQuery();
					lblErrorlabel.setText("Calculation is ended.");
					long stopTime = System.currentTimeMillis();
				    long elapsedTime = stopTime - startTime;
				    System.out.println("Elapsed Time for calculation :"+ elapsedTime);
				} catch (ClassNotFoundException e1) {
					e1.printStackTrace();
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (Exception e1) {
					e1.printStackTrace();
				}
			}
		});
		btnCreateUserItemMatrix.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				try {
					long startTime = System.currentTimeMillis();
					SimilarityCalculation simCal = new SimilarityCalculation("facebookdb_new");
					simCal.createUserItemMatrixWithLimit();
					lblErrorlabel.setText("Creating of User-Item is ended.");
					long stopTime = System.currentTimeMillis();
				    long elapsedTime = stopTime - startTime;
				    System.out.println("Elapsed Time for creating user-item matrix :"+ elapsedTime);
				} catch (ClassNotFoundException e1) {
					e1.printStackTrace();
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (Exception e1) {
					e1.printStackTrace();
				}
			}
		});
		btAllPageSimilarity.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					long startTime = System.currentTimeMillis();
					SimilarityCalculation simCal = new SimilarityCalculation();
					simCal.calculatePageSimilarityWithQuery();
					lblErrorlabel.setText("Basic Calculation is ended.");
					long stopTime = System.currentTimeMillis();
				    long elapsedTime = stopTime - startTime;
				    System.out.println("Elapsed Time for Page Similarity :"+ elapsedTime);
				} catch (ClassNotFoundException e1) {
					e1.printStackTrace();
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (Exception e1) {
					e1.printStackTrace();
				}
			}
		});
		btBasicSimilarity.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					long startTime = System.currentTimeMillis();
					SimilarityCalculation simCal = new SimilarityCalculation();
					simCal.calculateBasicSimilarity();
					lblErrorlabel.setText("Basic Calculation is ended.");
					long stopTime = System.currentTimeMillis();
				    long elapsedTime = stopTime - startTime;
				    System.out.println("Elapsed Time for Basic User Similarity :"+ elapsedTime);
				} catch (ClassNotFoundException e1) {
					e1.printStackTrace();
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (Exception e1) {
					e1.printStackTrace();
				}
			}
		});
		btnNewButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					long startTime = System.currentTimeMillis();
					SimilarityCalculation simCal = new SimilarityCalculation("facebookdb");
					simCal.calculateSimilarityPreferencedUserPearsonCorrelation(Integer.parseInt(personValue.getText()));
					lblErrorlabel.setText("User Calculation is ended.");
					long stopTime = System.currentTimeMillis();
				    long elapsedTime = stopTime - startTime;
				    System.out.println("Elapsed Time for Preferenced User Similarity :"+ elapsedTime);
				} catch (ClassNotFoundException e1) {
					e1.printStackTrace();
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (Exception e1) {
					e1.printStackTrace();
				}
			}
		});
		btnRndmUserSimilarity.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				try {
					long startTime = System.currentTimeMillis();
					SimilarityCalculation simCal = new SimilarityCalculation("facebookdb");
					simCal.calculateSimilarityRandomUser(Integer.parseInt(personValue.getText()));
					lblErrorlabel.setText("Random user Calculation is ended.");
					long stopTime = System.currentTimeMillis();
				    long elapsedTime = stopTime - startTime;
				    System.out.println(elapsedTime);
				} catch (ClassNotFoundException e1) {
					e1.printStackTrace();
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (Exception e1) {
					e1.printStackTrace();
				}
			}
		});
	}
}
