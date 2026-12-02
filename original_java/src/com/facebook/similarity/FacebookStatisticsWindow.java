package com.facebook.similarity;

import java.awt.EventQueue;

import javax.swing.JFrame;

import java.awt.BorderLayout;

import javax.swing.AbstractButton;
import javax.swing.JButton;

import java.awt.event.ActionListener;
import java.io.IOException;
import java.awt.event.ActionEvent;
import java.net.MalformedURLException;
import java.sql.SQLException;

import javax.swing.JLabel;

import java.awt.Color;

import javax.swing.JPanel;
import javax.swing.JTabbedPane;

import com.facebook.convertion.ConvertUserTable;

import java.awt.FlowLayout;
import javax.swing.JSplitPane;
import javax.swing.JSeparator;
import java.awt.GridLayout;
import javax.swing.JScrollPane;
import java.awt.Font;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

import org.apache.http.ParseException;
import org.json.JSONException;

import javax.swing.JTextPane;

public class FacebookStatisticsWindow {

	private JFrame frame;
	protected AbstractButton lblErrorlabel;
	private JTextField textField;
	private JTextField consoleTextField;

	/**
	 * Launch the application.
	 */
	public static void main(String[] args) {
		EventQueue.invokeLater(new Runnable() {
			public void run() {
				try {
					FacebookStatisticsWindow window = new FacebookStatisticsWindow();
					window.frame.setVisible(true);
				} catch (Exception e) {
					e.printStackTrace();
				}
			}
		});
	}

	/**
	 * Create the application.
	 */
	public FacebookStatisticsWindow() {
		initialize();
	}

	/**
	 * Initialize the contents of the frame.
	 */
	private void initialize() {
		frame = new JFrame();
		frame.setBounds(100, 100, 1281, 593);
		frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
		frame.getContentPane().setLayout(null);
		
		JPanel panel = new JPanel();
		panel.setBounds(0, 0, 1265, 358);
		frame.getContentPane().add(panel);
		panel.setLayout(null);
		
		JPanel panel_3 = new JPanel();
		panel_3.setBounds(21, 11, 1222, 53);
		panel.add(panel_3);
		panel_3.setLayout(null);
		
		JButton offlineConvertion = new JButton("OfflineConvertion");
		offlineConvertion.setBounds(914, 0, 117, 23);
		panel_3.add(offlineConvertion);
		
		JButton btnGetAllPagefans = new JButton("Get All Page_fans");
		btnGetAllPagefans.setBounds(0, 33, 117, 23);
		panel_3.add(btnGetAllPagefans);
		
		JButton btnGetOnlyfriends = new JButton("Get OnlyFriends");
		btnGetOnlyfriends.setBounds(127, 33, 109, 23);
		panel_3.add(btnGetOnlyfriends);
		
		JButton btnGetFriendsWith = new JButton("Get Friends with Degree");
		btnGetFriendsWith.setBounds(246, 33, 149, 23);
		panel_3.add(btnGetFriendsWith);
		
		JButton btnGetPagefans = new JButton("Get Page_Fans");
		btnGetPagefans.setBounds(527, 0, 105, 23);
		panel_3.add(btnGetPagefans);
		
		JButton btnGetUrllikesDetailed = new JButton("Get URL_Likes Detailed");
		btnGetUrllikesDetailed.setBounds(642, 0, 143, 23);
		panel_3.add(btnGetUrllikesDetailed);
		
		JLabel lblFacebookDataGathering = new JLabel("Facebook Data Gathering");
		lblFacebookDataGathering.setFont(new Font("Gill Sans MT", Font.PLAIN, 15));
		lblFacebookDataGathering.setBounds(55, 1, 154, 18);
		panel_3.add(lblFacebookDataGathering);
		JButton btnFillUserTableGraphAPI = new JButton("Get User Data with GRAPH aPI");
		btnFillUserTableGraphAPI.setBounds(405, 33, 179, 23);
		panel_3.add(btnFillUserTableGraphAPI);
		btnFillUserTableGraphAPI.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					FacebookConnect fCon = new FacebookConnect();
					fCon.getUserTableGraphAPIWithFoF();
				} catch (ClassNotFoundException e) {
					e.printStackTrace();
				} catch (SQLException e) {
					e.printStackTrace();
				}
				
			}
		});
		
		JButton btnGetUserInterest = new JButton("Get User Interest");
		btnGetUserInterest.setBounds(787, 0, 117, 23);
		panel_3.add(btnGetUserInterest);
		
		JButton btnFillUserTableNew = new JButton("Get New User Properties");
		btnFillUserTableNew.setBounds(595, 33, 151, 23);
		panel_3.add(btnFillUserTableNew);
		btnFillUserTableNew.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					FacebookConnect fCon = new FacebookConnect();
					fCon.getUserTableNewWithFoF();
				} catch (ClassNotFoundException e) {
					e.printStackTrace();
				} catch (SQLException e) {
					e.printStackTrace();
				}
				
			}
		});
		
		JButton btnFillUserTable = new JButton("Fill User Table");
		btnFillUserTable.setBounds(749, 33, 99, 23);
		panel_3.add(btnFillUserTable);
		btnFillUserTable.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					FacebookConnect fCon = new FacebookConnect();
					fCon.getUserTableWithFoF();
				} catch (ClassNotFoundException e) {
					e.printStackTrace();
				} catch (SQLException e) {
					e.printStackTrace();
				}
				
			}
		});
		btnGetUserInterest.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				FacebookConnect fb3;
				try {
					fb3 = new FacebookConnect();
					fb3.getUserInterestTables();
					lblErrorlabel.setText("ALL USER INTEREST TABLES FILLED!");
				} catch (ClassNotFoundException e3) {
					e3.printStackTrace();
				} catch (SQLException e3) {
					e3.printStackTrace();
				}
			}
		});
		btnGetUrllikesDetailed.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				FacebookConnect fb3;
				try {
					fb3 = new FacebookConnect();
					fb3.getURLLikesDetailed();
					lblErrorlabel.setText("ALL URL LIKES of FRIENDS and their FRIENDS are ADDED!");
				} catch (ClassNotFoundException e3) {
					e3.printStackTrace();
				} catch (SQLException e3) {
					e3.printStackTrace();
				}
			}
		});
		btnGetPagefans.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				FacebookConnect fb2;
				try {
					fb2 = new FacebookConnect();
					fb2.getPageFan();
					lblErrorlabel.setText("All Page_Fan pages updated!");
				} catch (ClassNotFoundException e3) {
					e3.printStackTrace();
				} catch (SQLException e3) {
					e3.printStackTrace();
				}
			}
		});
		btnGetFriendsWith.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				FacebookConnect fb3;
				try {
					fb3 = new FacebookConnect();
					fb3.getFriendsNetworkwithDegree();
					lblErrorlabel.setText("All Friends are updated with their degrees!");
				} catch (ClassNotFoundException e3) {
					e3.printStackTrace();
				} catch (SQLException e3) {
					e3.printStackTrace();
				}
			}
		});
		btnGetOnlyfriends.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				FacebookConnect fb3;
				try {
					fb3 = new FacebookConnect();
					fb3.getOnlyFriendsNetwork();
					lblErrorlabel.setText("Only Friends are updated!");
				} catch (ClassNotFoundException e3) {
					e3.printStackTrace();
				} catch (SQLException e3) {
					e3.printStackTrace();
				}
			}
		});
		btnGetAllPagefans.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				FacebookConnect fb;
				try {
					fb = new FacebookConnect();
					fb.getPageFanFromDB();
					lblErrorlabel.setText("All Page_Fan pages updated!");
				} catch (ClassNotFoundException e) {
					e.printStackTrace();
				} catch (SQLException e) {
					e.printStackTrace();
				}
				
			}
		});
		offlineConvertion.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					ConvertUserTable convert = new ConvertUserTable();
					convert.offlineConvertion();
					lblErrorlabel.setText("Offline convertion ended");
				} catch (ClassNotFoundException e) {
					e.printStackTrace();
				} catch (SQLException e) {
					e.printStackTrace();
				}
				
			}
		});
		
		JPanel panel_4 = new JPanel();
		panel_4.setBounds(712, 75, 253, 86);
		panel.add(panel_4);
		panel_4.setLayout(null);
		
		JButton btnNewButton = new JButton("DAKICK");
		btnNewButton.setBounds(120, 22, 69, 23);
		panel_4.add(btnNewButton);
		
		JButton btnDbpeda = new JButton("DBPEDIA");
		btnDbpeda.setBounds(35, 22, 75, 23);
		panel_4.add(btnDbpeda);
		
		JLabel lblNewLabel = new JLabel("Similarity Matrix");
		lblNewLabel.setBounds(69, 0, 108, 18);
		panel_4.add(lblNewLabel);
		lblNewLabel.setFont(new Font("Gill Sans MT", Font.PLAIN, 15));
		
		JButton btnCalculatedetailedmatrix = new JButton("CalculateDetailedMatrix");
		btnCalculatedetailedmatrix.setBounds(0, 52, 145, 23);
		panel_4.add(btnCalculatedetailedmatrix);
		
		JButton btnCalculatematrix = new JButton("CalculateMatrix");
		btnCalculatematrix.setBounds(146, 52, 107, 23);
		panel_4.add(btnCalculatematrix);
		btnCalculatematrix.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					SimilarityMatrix.calculateSimMatrixwithDetailedRatios();
					lblErrorlabel.setText("Similarities are calculated successfully");
				} catch (SQLException e) {
					e.printStackTrace();
				}
			}
		});
		btnCalculatedetailedmatrix.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				try {
					SimilarityMatrix sim2 = new SimilarityMatrix();
					sim2.calculateSimilarityMatrix();
					//sim2.calculateSimMatrixwithDetailedRatios();
					lblErrorlabel.setText("Similarities with Detailed information are calculated successfully");
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (ClassNotFoundException ex) {
					ex.printStackTrace();
				}
			}
		});
		btnDbpeda.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					SimilarityMatrix.calculatePreferenceRatioDBPedia();
					lblErrorlabel.setText("DBPEDIA and Facebook preference matching is completed");
				} catch (SQLException e1) {
					e1.printStackTrace();
				}
			}
		});
		btnNewButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					SimilarityMatrix.calculatePreferenceRatio();
					lblErrorlabel.setText("Dakick and Facebook preference matching is completed");
				} catch (SQLException e1) {
					e1.printStackTrace();
				}
			}
		});
		
		JButton btnDeleteAll = new JButton("Delete All");
		btnDeleteAll.setBackground(Color.RED);
		btnDeleteAll.setForeground(Color.WHITE);
		btnDeleteAll.setBounds(830, 182, 166, 67);
		btnDeleteAll.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				ConvertUserTable convertion2;
				try {
					convertion2 = new ConvertUserTable();
					convertion2.deleteALL();
				} catch (ClassNotFoundException e) {
					e.printStackTrace();
				} catch (SQLException e) {
					e.printStackTrace();
				}
			}
		});
		panel.add(btnDeleteAll);
		
		JPanel panel_6 = new JPanel();
		panel_6.setBounds(10, 67, 674, 23);
		panel.add(panel_6);
		panel_6.setLayout(null);
		
		
		JButton btnAddAllUsers = new JButton("Add All Users with DBpedia");
		btnAddAllUsers.setBounds(170, 0, 161, 23);
		panel_6.add(btnAddAllUsers);
		
		JButton btnAddAllUsersWithMeta = new JButton("Add All Users with DBpedia With Meta");
		btnAddAllUsersWithMeta.setBounds(341, 0, 213, 23);
		panel_6.add(btnAddAllUsersWithMeta);
		
		JLabel lblOldUserConvertion = new JLabel("Old User Convertion");
		lblOldUserConvertion.setBounds(0, 0, 135, 18);
		panel_6.add(lblOldUserConvertion);
		lblOldUserConvertion.setFont(new Font("Gill Sans MT", Font.PLAIN, 15));
		btnAddAllUsersWithMeta.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					ConvertUserTable convertion = new ConvertUserTable();
					convertion.convertFOAFwithDBpediaAndMetaClasses();
					lblErrorlabel.setText("Convertion of User Table with DBpedia into Allegrograph is completed");
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (ClassNotFoundException e) {
					e.printStackTrace();
				}
			}
		});
		btnAddAllUsers.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					ConvertUserTable convertion = new ConvertUserTable();
					convertion.convertFOAFwithDBpedia();
					lblErrorlabel.setText("Convertion of User Table with DBpedia into Allegrograph is completed");
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (ClassNotFoundException e) {
					e.printStackTrace();
				}
			}
		});
		
		JPanel panel_5 = new JPanel();
		panel_5.setBounds(10, 95, 674, 23);
		panel.add(panel_5);
		panel_5.setLayout(null);
		
		JButton btnAddPage = new JButton("Add All Pages");
		btnAddPage.setBounds(176, 0, 97, 23);
		panel_5.add(btnAddPage);
		
		JButton btnAddPageWithMeta = new JButton("Add All Pages With Meta");
		btnAddPageWithMeta.setBounds(468, 0, 149, 23);
		panel_5.add(btnAddPageWithMeta);
		
		JButton btnAddPageWithMetaExpanded = new JButton("Add All Pages With Meta Expanded");
		btnAddPageWithMetaExpanded.setBounds(271, 0, 201, 23);
		panel_5.add(btnAddPageWithMetaExpanded);
		
		JLabel lblOldPagesConvertion = new JLabel("Old Pages Convertion");
		lblOldPagesConvertion.setBounds(0, 0, 135, 18);
		panel_5.add(lblOldPagesConvertion);
		lblOldPagesConvertion.setFont(new Font("Gill Sans MT", Font.PLAIN, 15));
		btnAddPageWithMetaExpanded.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					ConvertUserTable convertion = new ConvertUserTable();
					try {
						convertion.convertPreferenceswithDBpediaWithMetaClassesExpanded();
					} catch (MalformedURLException e) {
						e.printStackTrace();
					}
					lblErrorlabel.setText("Convertion of Pages is completed");
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (ClassNotFoundException e) {
					e.printStackTrace();
				}
			}
		});
		btnAddPageWithMeta.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					ConvertUserTable convertion = new ConvertUserTable();
					try {
						convertion.convertPreferenceswithDBpediaWithMetaClasses();
					} catch (MalformedURLException e) {
						e.printStackTrace();
					}
					lblErrorlabel.setText("Convertion of Pages is completed");
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (ClassNotFoundException e) {
					e.printStackTrace();
				}
			}
		});
		btnAddPage.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					ConvertUserTable convertion = new ConvertUserTable();
					try {
						convertion.convertPagesNoSemantification();
					} catch (MalformedURLException e) {
						e.printStackTrace();
					}
					lblErrorlabel.setText("Convertion of Pages is completed");
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (ClassNotFoundException e) {
					e.printStackTrace();
				}
			}
		});
		
		JPanel panel_7 = new JPanel();
		panel_7.setBounds(555, 168, 263, 98);
		panel.add(panel_7);
		panel_7.setLayout(null);
		JButton btnAddAllUsersWithMetaExpanded = new JButton("Add All Users with DBpedia With Meta Expanded");
		btnAddAllUsersWithMetaExpanded.setBounds(0, 29, 263, 23);
		panel_7.add(btnAddAllUsersWithMetaExpanded);
		JButton addAllPagesButton = new JButton("Add All Pages No Semantify");
		addAllPagesButton.setBounds(10, 63, 253, 23);
		panel_7.add(addAllPagesButton);
		
		JLabel lblConvertionWithNo = new JLabel("Convertion with No Semantification");
		lblConvertionWithNo.setBounds(20, 0, 221, 18);
		panel_7.add(lblConvertionWithNo);
		lblConvertionWithNo.setFont(new Font("Gill Sans MT", Font.PLAIN, 15));
		addAllPagesButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				ConvertUserTable convertion;
				try {
					convertion = new ConvertUserTable();
					convertion.convertPreferenceswithDBpediaWithMetaClassesIndividualClassDetectionNew();
					lblErrorlabel.setText("Convertion done");
				} catch (SQLException e) {
					e.printStackTrace();
				} catch (Exception e) {
					e.printStackTrace();
				}
				
			}
		});
		btnAddAllUsersWithMetaExpanded.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					ConvertUserTable convertion = new ConvertUserTable();
					convertion.convertFOAFwithDBpediaAndMetaClassesExpanded();
					lblErrorlabel.setText("Convertion of User Table with DBpedia into Allegrograph is completed");
				} catch (SQLException e1) {
					e1.printStackTrace();
				} catch (ClassNotFoundException e) {
					e.printStackTrace();
				}
			}
		});
		
		JPanel panel_2 = new JPanel();
		panel_2.setBounds(284, 129, 249, 137);
		panel.add(panel_2);
		panel_2.setLayout(null);
		
		JButton btnConvertFbPages = new JButton("Convert FB Pages");
		btnConvertFbPages.setBounds(52, 33, 167, 23);
		panel_2.add(btnConvertFbPages);
		
		JButton btnConvertFbUsers = new JButton("Convert FB Users");
		btnConvertFbUsers.setBounds(52, 69, 167, 23);
		panel_2.add(btnConvertFbUsers);
		JButton btnAddPages2People = new JButton("Connect All Pages to People");
		btnAddPages2People.setBounds(52, 103, 167, 23);
		panel_2.add(btnAddPages2People);
		
		JLabel lblConvertion = new JLabel("Convertion");
		lblConvertion.setFont(new Font("Gill Sans MT", Font.PLAIN, 15));
		lblConvertion.setBounds(92, 4, 71, 18);
		panel_2.add(lblConvertion);
		btnAddPages2People.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
					try {
						ConvertUserTable convert = new ConvertUserTable();
						convert.connectPages2People();
					} catch (ClassNotFoundException e) {
						e.printStackTrace();
					} catch (SQLException e) {
						e.printStackTrace();
					}
					lblErrorlabel.setText("All Pages and people are connected.");
			}
		});
		btnConvertFbUsers.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				ConvertUserTable convertion;
				try {
					convertion = new ConvertUserTable();
					convertion.convertFOAFwithDBpediaAndMetaClassesExpandedIndividualClassDetection();
				} catch (ClassNotFoundException e1) {
					e1.printStackTrace();
				} catch (SQLException e1) {
					e1.printStackTrace();
				}
			}
		});
		btnConvertFbPages.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				ConvertUserTable convertion;
				try {
					convertion = new ConvertUserTable();
					convertion.convertPreferenceswithDBpediaWithMetaClassesIndividualClassDetection();
				} catch (ClassNotFoundException e1) {
					e1.printStackTrace();
				} catch (SQLException e1) {
					e1.printStackTrace();
				}
				lblErrorlabel.setText("Convertion of Pages is completed");
			}
		});
		
		JPanel panel_8 = new JPanel();
		panel_8.setBounds(1022, 75, 221, 152);
		panel.add(panel_8);
		panel_8.setLayout(null);
		JButton convertDBpediaQuerySemantification = new JButton("Check Dbpedia Semantification");
		convertDBpediaQuerySemantification.setBounds(10, 59, 201, 23);
		panel_8.add(convertDBpediaQuerySemantification);
		JButton getTBOX4DBPEDIAButton = new JButton("GET TBOX 4 DBPEDIA");
		getTBOX4DBPEDIAButton.setBounds(10, 112, 201, 36);
		panel_8.add(getTBOX4DBPEDIAButton);
		
		JLabel label = new JLabel("Convertion with No Semantification");
		label.setHorizontalAlignment(SwingConstants.CENTER);
		label.setBounds(0, 0, 221, 18);
		panel_8.add(label);
		label.setFont(new Font("Gill Sans MT", Font.PLAIN, 15));
		
		textField = new JTextField();
		textField.setHorizontalAlignment(SwingConstants.CENTER);
		textField.setBounds(10, 29, 201, 20);
		panel_8.add(textField);
		textField.setColumns(10);
		
		JButton button = new JButton("Check DAKICK Semantification");
		button.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				ConvertUserTable convertion;
				try {
					convertion = new ConvertUserTable();
					consoleTextField.setText(convertion.freeTextMatch(textField.getText().toString(), convertion.connectAGraph()).toString());
				} catch (ClassNotFoundException e1) {
					e1.printStackTrace();
				} catch (SQLException e1) {
					e1.printStackTrace();
				}
			}
		});
		button.setBounds(10, 88, 201, 23);
		panel_8.add(button);
		getTBOX4DBPEDIAButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				ConvertUserTable convertion;
				try {
					convertion = new ConvertUserTable();
					convertion.getAllTBOXFromDBpedia();
					lblErrorlabel.setText("Convertion done");
				} catch (SQLException e) {
					e.printStackTrace();
				} catch (Exception e) {
					e.printStackTrace();
				}
				
			}
		});
		convertDBpediaQuerySemantification.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				ConvertUserTable convertion;
				try {
					convertion = new ConvertUserTable();
					convertion.searchDBpediaABOXTBOXSeperated(textField.getText());
					consoleTextField.setText(convertion.searchDBpediaABOXTBOXSeperated(textField.getText()).toString());
				} catch (ClassNotFoundException e1) {
					e1.printStackTrace();
				} catch (SQLException e1) {
					e1.printStackTrace();
				}
			}
		});
		
		JPanel panel_1 = new JPanel();
		panel_1.setBounds(10, 129, 264, 179);
		panel.add(panel_1);
		panel_1.setLayout(null);
		JButton convertDBpediaSpotlightButton = new JButton("Convert Pages with DBpedia Spotlight");
		convertDBpediaSpotlightButton.setBounds(10, 107, 244, 30);
		panel_1.add(convertDBpediaSpotlightButton);
		JButton testDBpediaSpotlightButton = new JButton("Test Pages with DBpedia Spotlight");
		testDBpediaSpotlightButton.setBounds(10, 77, 244, 30);
		panel_1.add(testDBpediaSpotlightButton);
		JButton checkDBpediaSpotlightButton = new JButton("Check DBpedia Spotlight");
		checkDBpediaSpotlightButton.setBounds(10, 45, 244, 32);
		panel_1.add(checkDBpediaSpotlightButton);
		
		JLabel lblDbpediaSpotlight = new JLabel("DBpedia Spotlight");
		lblDbpediaSpotlight.setFont(new Font("Gill Sans MT", Font.PLAIN, 15));
		lblDbpediaSpotlight.setBounds(85, 0, 108, 18);
		panel_1.add(lblDbpediaSpotlight);
		
		JButton btnTestPagesWith = new JButton("Test Ontology Pages With DBpedia Spotlight");
		btnTestPagesWith.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				ConvertUserTable convertion;
				try {
					convertion = new ConvertUserTable();
					convertion.testPreferencesFromOntologywithDBpediaSpotlight();
				} catch (ParseException e2) {
					// TODO Auto-generated catch block
					e2.printStackTrace();
				} catch (IOException e2) {
					// TODO Auto-generated catch block
					e2.printStackTrace();
				} catch (JSONException e2) {
					// TODO Auto-generated catch block
					e2.printStackTrace();
				} catch (ClassNotFoundException e1) {
					// TODO Auto-generated catch block
					e1.printStackTrace();
				} catch (SQLException e1) {
					// TODO Auto-generated catch block
					e1.printStackTrace();
				}
				
			}
		});
		btnTestPagesWith.setBounds(10, 138, 244, 30);
		panel_1.add(btnTestPagesWith);
		
		JButton btnClearRecursiveTyping = new JButton("Clear Recursive Typing");
		btnClearRecursiveTyping.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				ConvertUserTable convertion;
				try {
					convertion = new ConvertUserTable();
					convertion.clearRecursiveTyping();
				} catch (ClassNotFoundException e) {
					// TODO Auto-generated catch block
					e.printStackTrace();
				} catch (SQLException e) {
					// TODO Auto-generated catch block
					e.printStackTrace();
				}
				
			}
		});
		btnClearRecursiveTyping.setBounds(1022, 272, 221, 36);
		panel.add(btnClearRecursiveTyping);
		
		JButton btnClearFalseSemantification = new JButton("Clear False Semantification");
		btnClearFalseSemantification.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				ConvertUserTable convertion;
				try {
					convertion = new ConvertUserTable();
					convertion.clearFalseTyping();
				} catch (ClassNotFoundException e1) {
					// TODO Auto-generated catch block
					e1.printStackTrace();
				} catch (SQLException e1) {
					// TODO Auto-generated catch block
					e1.printStackTrace();
				}
			}
		});
		btnClearFalseSemantification.setBounds(1022, 311, 221, 36);
		panel.add(btnClearFalseSemantification);
		
		JButton btnAddTboxOwlclass = new JButton("Add TBOX OWL:Class");
		btnAddTboxOwlclass.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				ConvertUserTable convertion;
				try {
					convertion = new ConvertUserTable();
					convertion.addOWLCLASStoRDFTYPE();
				} catch (ClassNotFoundException e1) {
					// TODO Auto-generated catch block
					e1.printStackTrace();
				} catch (SQLException e1) {
					// TODO Auto-generated catch block
					e1.printStackTrace();
				}
			}
		});
		btnAddTboxOwlclass.setBounds(1022, 230, 221, 36);
		panel.add(btnAddTboxOwlclass);
		checkDBpediaSpotlightButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				ConvertUserTable convertion;
				try {
					convertion = new ConvertUserTable();
					convertion.checkDBpediaSpotlight("Tanju Okan 1938-1996");
					lblErrorlabel.setText("Errors Fixed");
				} catch (SQLException e) {
					e.printStackTrace();
				} catch (Exception e) {
					e.printStackTrace();
				}
				
			}
		});
		testDBpediaSpotlightButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				ConvertUserTable convertion;
				try {
					convertion = new ConvertUserTable();
					convertion.testPreferenceswithDBpediaSpotlight();
					lblErrorlabel.setText("Convertion done");
				} catch (SQLException e) {
					e.printStackTrace();
				} catch (Exception e) {
					e.printStackTrace();
				}
				
			}
		});
		convertDBpediaSpotlightButton.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				ConvertUserTable convertion;
				try {
					convertion = new ConvertUserTable();
					convertion.convertPreferenceswithDBpediaSpotlight();
					lblErrorlabel.setText("Convertion done");
				} catch (SQLException e) {
					e.printStackTrace();
				} catch (Exception e) {
					e.printStackTrace();
				}
				
			}
		});
	
		
		final JLabel lblErrorlabel = new JLabel("ErrorLabel");
		lblErrorlabel.setBounds(0, 528, 1265, 26);
		lblErrorlabel.setHorizontalAlignment(SwingConstants.CENTER);
		lblErrorlabel.setForeground(Color.RED);
		frame.getContentPane().add(lblErrorlabel);
		
		consoleTextField = new JTextField();
		consoleTextField.setBounds(10, 465, 1234, 78);
		frame.getContentPane().add(consoleTextField);
		consoleTextField.setColumns(10);
		
		JButton btnGetUrllikes = new JButton("Get URL_Likes");
		btnGetUrllikes.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				FacebookConnect fb3;
				try {
					fb3 = new FacebookConnect();
					fb3.getURLLikes();
					lblErrorlabel.setText("ALL URL LIKES of FRIENDS are ADDED!");
				} catch (ClassNotFoundException e3) {
					e3.printStackTrace();
				} catch (SQLException e3) {
					e3.printStackTrace();
				}
			}
		});
		
		JButton btnCalculatematrixwithtypes = new JButton("CalculateMatrixWithTypes");
		btnCalculatematrixwithtypes.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent arg0) {
				try {
					SimilarityMatrix.calculateFriendSimMatrixwithTypes();
					lblErrorlabel.setText("Similarities with type similarities are calculated successfully");
				} catch (SQLException e1) {
					e1.printStackTrace();
				}
			}
		});
	}
}
