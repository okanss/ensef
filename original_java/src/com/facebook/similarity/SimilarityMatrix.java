package com.facebook.similarity;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.openrdf.repository.RepositoryException;

import com.facebook.GraphReader.FqlFriendPageFans;
import com.franz.agraph.jena.AGGraph;
import com.franz.agraph.jena.AGGraphMaker;
import com.franz.agraph.jena.AGModel;
import com.franz.agraph.jena.AGQuery;
import com.franz.agraph.jena.AGQueryExecutionFactory;
import com.franz.agraph.jena.AGQueryFactory;
import com.franz.agraph.repository.AGCatalog;
import com.franz.agraph.repository.AGRepository;
import com.franz.agraph.repository.AGRepositoryConnection;
import com.franz.agraph.repository.AGServer;
import com.hp.hpl.jena.query.Query;
import com.hp.hpl.jena.query.QueryExecution;
import com.hp.hpl.jena.query.QueryExecutionFactory;
import com.hp.hpl.jena.query.QueryFactory;

public class SimilarityMatrix {
	private static FillDatabase db;
	private static AGModel model;
	//INFORMATION ABOUT THE ALLEGROGRAPH SERVER
	static private final String SERVER_URL = "REDACTED";
	static private final String CATALOG_ID = "/";
	static private final String REPOSITORY_ID = "DAKICK";
	static private final String USERNAME = "REDACTED";
	static private final String PASSWORD = "REDACTED";
	//static private final String TEMPORARY_DIRECTORY = "";
	//NAMESPACE FOR SPARQL QUERIES
	static final String FOAF_NS = "http://xmlns.com/foaf/0.1/";
	
	public SimilarityMatrix() throws ClassNotFoundException, SQLException
	{
		db = new FillDatabase();
		model = ConnectAGraph();
	}
	//CONNECTING TO ALLEGROGRAPH DB, CREATES A MAKER FOR DAKICK SERVER AND RETURN MAKER OR RETURN NULL
	private AGModel ConnectAGraph() {
		AGModel dakickModel = null;
		try {
			AGServer server = new AGServer(SERVER_URL,USERNAME,PASSWORD);
			AGCatalog catalog = server.getCatalog(CATALOG_ID);
			AGRepository dakickRepository = catalog.openRepository(REPOSITORY_ID);
			AGRepositoryConnection dakickConn = dakickRepository.getConnection(); 
			AGGraphMaker dakickMaker = new AGGraphMaker(dakickConn);
			AGGraph dakickGraph = dakickMaker.getGraph();
			dakickModel = new AGModel(dakickGraph);
			
		} catch (RepositoryException e) {
			e.printStackTrace();
		}
		
		return dakickModel;
	}
	public static void calculateSimMatrix() throws SQLException
	{
		double similarityRatio=0;
		int usrCounter=0;
		//Gathering two friends from friend table
		Statement st = db.getCon().createStatement();
		ResultSet result = st.executeQuery("SELECT * FROM friendOnly");
		
		 //For each friends in friend table
		 while(result.next())
		 {
			 String uid1 =  result.getString("uid1");
			 String uid2 =  result.getString("uid2");
			 Statement st2 = db.getCon().createStatement();
			 ResultSet resultPageFan = st2.executeQuery("SELECT * FROM page_fan WHERE uid = '"+uid1+"'");
			 int resultPageFanCount = 0;
			 while(resultPageFan.next())
				 resultPageFanCount++;
			
			 ResultSet resultPageFan3 = st2.executeQuery("SELECT * FROM page_fan WHERE uid = '"+uid2+"'");
			 int resultPageFanCount3 = 0;
			 while(resultPageFan3.next())
				 resultPageFanCount3++;
			 
			 if((resultPageFanCount == 0) || (resultPageFanCount3 == 0))
			 {
				 similarityRatio = 0;
				 st2.executeUpdate("INSERT INTO friendshiprate (uid1,uid2,rating) VALUES ('"
						 +uid1+"','"
						 +uid2+"',"
						 +similarityRatio+")");
				 st2.executeUpdate("INSERT INTO friendshiprate (uid1,uid2,rating) VALUES ('"
						 +uid2+"','"
						 +uid2+"',"
						 +similarityRatio+")");
			 }else{
				 ResultSet resultPageFan2 = st2.executeQuery("SELECT * FROM page_fan WHERE uid = '"+uid1+"'");
				 usrCounter = 0;
				 while(resultPageFan2.next())
				 {
					 //Get the user's page_fan information
					 FqlFriendPageFans firstPersonsPage = new FqlFriendPageFans();
					 firstPersonsPage.setUid(resultPageFan2.getString("uid"));
					 firstPersonsPage.setPage_id(resultPageFan2.getString("Page_id"));
					 firstPersonsPage.setCreated_time(resultPageFan2.getString("created_time"));
					 firstPersonsPage.setProfile_section(resultPageFan2.getString("profile_section"));
					 firstPersonsPage.setType(resultPageFan2.getString("type"));
					 Statement st3 = db.getCon().createStatement();
					 ResultSet resultPageFan4 = st3.executeQuery("SELECT * FROM page_fan WHERE uid = '"+result.getString("uid2")+"' AND Page_id = '"+firstPersonsPage.getPage_id()+"'");
					 if(resultPageFan4.next())
						 usrCounter++;
				 }
				 similarityRatio = (double)usrCounter/resultPageFanCount;
				 st2.executeUpdate("INSERT INTO friendshiprate (uid1,uid2,rating) VALUES ('"
						 +uid1+"','"
						 +uid2+"',"
						 +similarityRatio+")");
				 
				 similarityRatio = (double)usrCounter/resultPageFanCount3;
				 st2.executeUpdate("INSERT INTO friendshiprate (uid1,uid2,rating) VALUES ('"
						 +uid2+"','"
						 +uid1+"',"
						 +similarityRatio+")");
			 }
			 
		 }
		 System.out.println("End of Calculation");
	}
	public static void calculateFriendSimMatrixwithTypes() throws SQLException
	{
		double similarityRatio1=0.0 ,similarityRatio2 = 0.0;
		int usrCounter=0;
		//Gathering two friends from friend table
		Statement st = db.getCon().createStatement();
		ResultSet result = st.executeQuery("SELECT * FROM friendOnly");
		
		 //For each friends in friend table
		 while(result.next())
		 {
			 String uid1 =  result.getString("uid1");
			 String uid2 =  result.getString("uid2");
			 Statement st2 = db.getCon().createStatement();
			 ResultSet resultPageFan = st2.executeQuery("SELECT * FROM page_fan_detailed WHERE uid = '"+uid1+"'");
			 int resultPageFanCount = 0;
			 while(resultPageFan.next())
				 resultPageFanCount++;
			
			 ResultSet resultPageFan3 = st2.executeQuery("SELECT * FROM page_fan_detailed WHERE uid = '"+uid2+"'");
			 int resultPageFanCount3 = 0;
			 while(resultPageFan3.next())
				 resultPageFanCount3++;
			 
			 if((resultPageFanCount == 0) || (resultPageFanCount3 == 0))
			 {
				 //Which means that at least one of the users have page_fan page
				 st2.executeUpdate("INSERT INTO friendshipratewithtype (uid1,uid2,rating) VALUES ('"
						 +uid1+"','"
						 +uid2+"',"
						 +similarityRatio1+")");
				 st2.executeUpdate("INSERT INTO friendshipratewithtype (uid1,uid2,rating) VALUES ('"
						 +uid2+"','"
						 +uid1+"',"
						 +similarityRatio2+")");
			 }else{
				 ResultSet resultPageFan2 = st2.executeQuery("SELECT * FROM page_fan_detailed WHERE uid = '"+uid1+"'");
				 usrCounter = 0;
				 Statement st3 = db.getCon().createStatement();
				 while(resultPageFan2.next())
				 {
					 //Get the user's page_fan information
					 FqlFriendPageFans firstPersonsPage = new FqlFriendPageFans();
					 firstPersonsPage.setUid(resultPageFan2.getString("uid"));
					 firstPersonsPage.setPage_id(resultPageFan2.getString("Page_id"));
					 firstPersonsPage.setCreated_time(resultPageFan2.getString("created_time"));
					 firstPersonsPage.setProfile_section(resultPageFan2.getString("profile_section"));
					 firstPersonsPage.setType(resultPageFan2.getString("type"));
					 ResultSet resultPageFan4 = st3.executeQuery("SELECT * FROM page_fan_detailed WHERE uid = '"+result.getString("uid2")+"' AND Page_id = '"+firstPersonsPage.getPage_id()+"'");
					 //If there is a page_id with the actual target user's id then target user share a page_fan page with actual user
					 if(resultPageFan4.next())
						 usrCounter++;
				 }
				 ResultSet resultPageFanTypeCount = st2.executeQuery("SELECT type, COUNT(*) FROM page_fan_detailed WHERE uid = '"+uid1+"' GROUP BY type");
				 int typeCounter = 0;
				 int pageFanTypeCount1 = 0;
				 int pageFanTypeCount2 = 0;
				 while(resultPageFanTypeCount.next())
				 {
					 pageFanTypeCount1++;
					 String type1 = resultPageFanTypeCount.getString("type");
					 //int typeCount1 = resultPageFanTypeCount.getInt(2);//we are not using this typeCount attribute at the moment
					 ResultSet resultPageFanTypeCount2 = st3.executeQuery("SELECT type, COUNT(*) FROM page_fan_detailed WHERE uid = '"+uid2+"' GROUP BY type");
					 pageFanTypeCount2 = 0;
					 while(resultPageFanTypeCount2.next())
					 {
						 pageFanTypeCount2++;
						 if(type1.equals(resultPageFanTypeCount2.getString("type")))
						 {
							 //int typeCount2 = resultPageFanTypeCount2.getInt(2);//we are not using this typeCount attribute at the moment
							 typeCounter++;
							 break;
						 }
					 } 
				 }
					 
				
				 double typeBasedSimRatio1 = (double)typeCounter/pageFanTypeCount1;
				 double typeBasedSimRatio2 = (double)typeCounter/pageFanTypeCount2;
				 // We are dividing to the actual user's page_fan page count to make the similarity more personal
				 similarityRatio1 = (double)((usrCounter/resultPageFanCount)*0.6)+((typeBasedSimRatio1)*0.4);
				 similarityRatio2 = (double)((usrCounter/resultPageFanCount3)*0.6)+((typeBasedSimRatio2)*0.4); 
				 st2.executeUpdate("INSERT INTO friendshipratewithtype (uid1,uid2,rating) VALUES ('"
						 +uid1+"','"
						 +uid2+"',"
						 +similarityRatio1+")");
				 st2.executeUpdate("INSERT INTO friendshipratewithtype (uid1,uid2,rating) VALUES ('"
						 +uid2+"','"
						 +uid1+"',"
						 +similarityRatio2+")");
			 }
			 
		 }
		 System.out.println("End of Calculation");
	}
	public static void calculateSimMatrixwithTypesUrlLikes() throws SQLException
	{
		double similarityRatio=0;
		int usrCounter=0;
		//Gathering two friends from friend table
		Statement st = db.getCon().createStatement();
		ResultSet result = st.executeQuery("SELECT * FROM friendOnly");
		
		 //For each friends in friend table
		 while(result.next())
		 {
			 String uid1 =  result.getString("uid1");
			 String uid2 =  result.getString("uid2");
			 Statement st2 = db.getCon().createStatement();
			 ResultSet resultPageFan = st2.executeQuery("SELECT * FROM page_fan_detailed WHERE uid = '"+uid1+"'");
			 int resultPageFanCount = 0;
			 while(resultPageFan.next())
				 resultPageFanCount++;
			
			 ResultSet resultPageFan3 = st2.executeQuery("SELECT * FROM page_fan_detailed WHERE uid = '"+uid2+"'");
			 int resultPageFanCount3 = 0;
			 while(resultPageFan3.next())
				 resultPageFanCount3++;
			 
			 if((resultPageFanCount == 0) || (resultPageFanCount3 == 0))
			 {
				 //Which means that none of the users have page_fan page
				 similarityRatio = 0;
				 st2.executeUpdate("INSERT INTO friendshipratewithtype (uid1,uid2,rating) VALUES ('"
						 +uid1+"','"
						 +uid2+"',"
						 +similarityRatio+")");
				 st2.executeUpdate("INSERT INTO friendshipratewithtype (uid1,uid2,rating) VALUES ('"
						 +uid2+"','"
						 +uid1+"',"
						 +similarityRatio+")");
			 }else{
				 ResultSet resultPageFan2 = st2.executeQuery("SELECT * FROM page_fan_detailed WHERE uid = '"+uid1+"'");
				 usrCounter = 0;
				 Statement st3 = db.getCon().createStatement();
				 while(resultPageFan2.next())
				 {
					 //Get the user's page_fan information
					 FqlFriendPageFans firstPersonsPage = new FqlFriendPageFans();
					 firstPersonsPage.setUid(resultPageFan2.getString("uid"));
					 firstPersonsPage.setPage_id(resultPageFan2.getString("Page_id"));
					 firstPersonsPage.setCreated_time(resultPageFan2.getString("created_time"));
					 firstPersonsPage.setProfile_section(resultPageFan2.getString("profile_section"));
					 firstPersonsPage.setType(resultPageFan2.getString("type"));
					 ResultSet resultPageFan4 = st3.executeQuery("SELECT * FROM page_fan_detailed WHERE uid = '"+result.getString("uid2")+"' AND Page_id = '"+firstPersonsPage.getPage_id()+"'");
					 //If there is a page_id with the actual target user's id then target user share a page_fan page with actual user
					 if(resultPageFan4.next())
						 usrCounter++;
				 }
				 ResultSet resultPageFanTypeCount = st2.executeQuery("SELECT type, COUNT(*) FROM page_fan_detailed WHERE uid = '"+uid1+"'");
				 ResultSet resultPageFanTypeCount2 = st3.executeQuery("SELECT type, COUNT(*) FROM page_fan_detailed WHERE uid = '"+uid2+"'");
				 int typeCounter = 0;
				 while(resultPageFanTypeCount.next())
				 {
					 String type1 = resultPageFanTypeCount.getString("type");
					 while(resultPageFanTypeCount2.next())
					 {
						 if(type1.equals(resultPageFanTypeCount2.getString("type")))
						 {
							 typeCounter++;
						 }
					 } 
				 }
					 
				
				 double typeBasedSimRatio = (double)(2*typeCounter/(resultPageFanCount+resultPageFanCount3));
				 // We are dividing to the actual user's page_fan page count to make the similarity more personal
				 similarityRatio = (double)(((usrCounter/resultPageFanCount)*0.6)+((typeBasedSimRatio)*0.4)); 
				 st2.executeUpdate("INSERT INTO friendshipratewithtype (uid1,uid2,rating) VALUES ('"
						 +uid1+"','"
						 +uid2+"',"
						 +similarityRatio+")");
				 
				 similarityRatio = (double)usrCounter/resultPageFanCount3;
				 st2.executeUpdate("INSERT INTO friendshipratewithtype (uid1,uid2,rating) VALUES ('"
						 +uid2+"','"
						 +uid1+"',"
						 +similarityRatio+")");
			 }
			 
		 }
		 System.out.println("End of Calculation");
	}
	public static void calculateSimMatrixwithDetailedRatios() throws SQLException
	{
		double similarityRatio=0;
		int exactMatchCounter=0;
		//Gathering two friends from friend table
		Statement st = db.getCon().createStatement();
		ResultSet result = st.executeQuery("SELECT * FROM friend");
		
		 //For each friends in friend table
		 while(result.next())
		 {
			 String uid1 =  result.getString("uid1");
			 String uid2 =  result.getString("uid2");
			 Statement st2 = db.getCon().createStatement();
			 ResultSet resultPageFan = st2.executeQuery("SELECT type,COUNT(*) FROM page_fan_detailed WHERE uid = '"+uid1+"' GROUP BY type");
			 int resultPageFanCount2 = 0;
			 while(resultPageFan.next())
				 resultPageFanCount2++;
			 Statement st3 = db.getCon().createStatement();
			 ResultSet resultPageFan3 = st3.executeQuery("SELECT type,COUNT(*) FROM page_fan_detailed WHERE uid = '"+uid2+"' GROUP BY type");
			 int resultPageFanCount3 = 0;
			 while(resultPageFan3.next())
				 resultPageFanCount3++;
			 
			 if((resultPageFanCount2 == 0) || (resultPageFanCount3 == 0))//Either one of them have no page_fan likes similarity instantly fixed to zero
			 {
				 similarityRatio = 0;
				 st2.executeUpdate("INSERT INTO friendshipratedetailed (uid1,uid2,rating) VALUES ('"
						 +uid1+"','"
						 +uid2+"',"
						 +similarityRatio+")");
				 st2.executeUpdate("INSERT INTO friendshipratedetailed (uid1,uid2,rating) VALUES ('"
						 +uid2+"','"
						 +uid1+"',"
						 +similarityRatio+")");
			 }else{
				 ResultSet resultPageFan2 = st2.executeQuery("SELECT * FROM page_fan_detailed WHERE uid = '"+uid1+"'");
				 exactMatchCounter = 0;
				 
				 while(resultPageFan2.next())
				 {
					 //Get the user's page_fan information
					 FqlFriendPageFans firstPersonsPage = new FqlFriendPageFans();
					 firstPersonsPage.setUid(resultPageFan2.getString("uid"));
					 firstPersonsPage.setPage_id(resultPageFan2.getString("Page_id"));
					 firstPersonsPage.setCreated_time(resultPageFan2.getString("created_time"));
					 firstPersonsPage.setProfile_section(resultPageFan2.getString("profile_section"));
					 firstPersonsPage.setType(resultPageFan2.getString("type"));
					 Statement st4 = db.getCon().createStatement();
					 ResultSet resultPageFan4 = st4.executeQuery("SELECT * FROM page_fan_detailed WHERE uid = '"+uid2+"' AND Page_id = '"+firstPersonsPage.getPage_id()+"'");
					 if(resultPageFan4.next())//This means we have an exact page_fan page ID match between friends
						 exactMatchCounter++;
					 ResultSet resultPageFan5 = st4.executeQuery("SELECT * FROM page_fan_detailed WHERE uid = '"+uid2+"' AND type = '"+firstPersonsPage.getType()+"'");
					 if(resultPageFan5.next()) {
					}
						 
				 }
				 similarityRatio = (double)exactMatchCounter/resultPageFanCount2;
				 st2.executeUpdate("INSERT INTO friendshipratedetailed (uid1,uid2,rating) VALUES ('"
						 +uid1+"','"
						 +uid2+"',"
						 +similarityRatio+")");
				 
				 similarityRatio = (double)exactMatchCounter/resultPageFanCount3;
				 st2.executeUpdate("INSERT INTO friendshipratedetailed (uid1,uid2,rating) VALUES ('"
						 +uid2+"','"
						 +uid1+"',"
						 +similarityRatio+")");
			 }
			 
		 }
		 System.out.println("End of Calculation");
	}
	/***********************************************************************************
	 * This method removes the people from similarity table whom have zero similarities
	 * with anyone in the social network. Method first get the user list and then query
	 * similarity table with the user_id for at least one similarity record. If not it
	 * removes all the zero similarity records.  
	 * @throws SQLException 
	 ***********************************************************************************/
	public static void removeBlankPeople() throws SQLException
	{
		//Gathering two friends from friend table
		Statement st = db.getCon().createStatement();
		ResultSet result = st.executeQuery("SELECT uid FROM user");
		while(result.next())
		{
			String uid = result.getString("uid");
			Statement st2 = db.getCon().createStatement();
			ResultSet resultRating = st2.executeQuery("SELECT rating FROM friendshipratewithtype WHERE uid1 = '"+uid+"' OR uid2 ='"+uid+"'");
			boolean del = true;
			while(resultRating.next())
			{
				if(resultRating.getFloat("rating")!=0.0)
					del = false;
			}
			if(del)
			{
				Statement st3 = db.getCon().createStatement();
				st3.executeUpdate("DELETE FROM friendshipratewithtype WHERE uid1 = '"+uid+"' OR uid2 ='"+uid+"'");
			}
		}
	}
	/*********************************************************************************
	 * This method calculates similarities based on page_fan URL exact matches and 
	 * page_fan likes type matches. Also in addition it is not based on friend relationship
	 * method calculates all possible duos.
	 *********************************************************************************/
	public void calculateSimilarityMatrix() throws SQLException 
	{
		double similarityRatio1 = 0.0, similarityRatio2 = 0.0;
		int usrCounter=0;
		//Gathering information about a user
		Statement st = db.getCon().createStatement();
		ResultSet result = st.executeQuery("SELECT * FROM user ORDER BY uid DESC");
		
		 //For each user in the database
		 while(result.next())
		 {
			 Statement st3 = db.getCon().createStatement();
			 String uid1 =  result.getString("uid");
			 ResultSet resultPageFan = st3.executeQuery("SELECT uid, COUNT(Page_id) FROM page_fan_detailed WHERE uid = '"+uid1+"' GROUP BY uid");
			 int resultPageFanCount = 0;
			 while(resultPageFan.next())
				 resultPageFanCount =  resultPageFan.getInt(2);
			 
			 if(resultPageFanCount != 0)
			 {
				 //Gathering information about the second user
				 Statement st2 = db.getCon().createStatement();
				 ResultSet result2 = st2.executeQuery("SELECT * FROM user WHERE uid != '"+uid1+"' ORDER BY uid DESC");
				 
				
				 while(result2.next())
				 {
					 String uid2 = result2.getString("uid");
					 Statement stx = db.getCon().createStatement();
					 Statement sty = db.getCon().createStatement();
					 ResultSet resultN1 = stx.executeQuery("SELECT * FROM friendshipratedetailed WHERE uid1 = '"+uid2+"' AND uid2 = '"+uid1+"'");
					 ResultSet resultN2 = sty.executeQuery("SELECT * FROM friendshipratedetailed WHERE uid1 = '"+uid1+"' AND uid2 = '"+uid2+"'");
					 if(!resultN1.next() && !resultN2.next())
					 {
						 ResultSet resultPageFan3 = st3.executeQuery("SELECT uid, COUNT(Page_id) FROM page_fan_detailed WHERE uid = '"+uid2+"' GROUP BY uid");
						 int resultPageFanCount3 = 0;
						 while(resultPageFan3.next())
							 resultPageFanCount3 =  resultPageFan3.getInt(2);
						 
						 if((resultPageFanCount == 0) || (resultPageFanCount3 == 0))
						 {
							 System.out.println("There is no page_fan page liked by one of "+uid1+" and "+uid2);
							 /*
							 //Which means that at least one of the users have page_fan page
							 st2.executeUpdate("INSERT INTO friendshipratedetailed (uid1,uid2,rating) VALUES ('"
									 +uid1+"','"
									 +uid2+"',"
									 +similarityRatio1+")");
							 st2.executeUpdate("INSERT INTO friendshipratedetailed (uid1,uid2,rating) VALUES ('"
									 +uid2+"','"
									 +uid1+"',"
									 +similarityRatio2+")");
									 */
						 }else{
							 ResultSet resultPageFan2 = st3.executeQuery("SELECT * FROM page_fan_detailed WHERE uid = '"+uid1+"'");
							 usrCounter = 0;
							 Statement st4 = db.getCon().createStatement();
							 while(resultPageFan2.next())
							 {
								 //Get the user's page_fan information
								 FqlFriendPageFans firstPersonsPage = new FqlFriendPageFans();
								 firstPersonsPage.setUid(resultPageFan2.getString("uid"));
								 firstPersonsPage.setPage_id(resultPageFan2.getString("Page_id"));
								 firstPersonsPage.setCreated_time(resultPageFan2.getString("created_time"));
								 firstPersonsPage.setProfile_section(resultPageFan2.getString("profile_section"));
								 firstPersonsPage.setType(resultPageFan2.getString("type"));
								 ResultSet resultPageFan4 = st4.executeQuery("SELECT COUNT(*) FROM page_fan_detailed WHERE uid = '"+uid2+"' AND Page_id = '"+firstPersonsPage.getPage_id()+"'");
								 //If there is a page_id with the actual target user's id then target user share a page_fan page with actual user
								 if(resultPageFan4.next()) //This is an exact match between users
									 usrCounter = resultPageFan4.getInt(1);
								 //If we want to add more information to these choices we must find more information about the page
								 String queryString = "";
									 AGQuery sparql = AGQueryFactory.create(queryString);
									 QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
									 try{
										 com.hp.hpl.jena.query.ResultSet queryResults = qe.execSelect();
										 while(queryResults.hasNext())
										 {
											 //QuerySolution queryResult = queryResults.next();
										 }
									 }finally{
										 qe.close();
									 } 
							 }
							 ResultSet resultPageFanTypeCount = st4.executeQuery("SELECT type, COUNT(*) FROM page_fan_detailed WHERE uid = '"+uid1+"' GROUP BY type");
							 int typeCounter = 0;
							 int pageFanTypeCount1 = 0;
							 int pageFanTypeCount2 = 0;
							 while(resultPageFanTypeCount.next())
							 {
								 pageFanTypeCount1++;
								 String type1 = resultPageFanTypeCount.getString("type");
								 //int typeCount1 = resultPageFanTypeCount.getInt(2);//we are not using this typeCount attribute at the moment
								 ResultSet resultPageFanTypeCount2 = st3.executeQuery("SELECT type, COUNT(*) FROM page_fan_detailed WHERE uid = '"+uid2+"' GROUP BY type");
								 pageFanTypeCount2 = 0;
								 while(resultPageFanTypeCount2.next())
								 {
									 pageFanTypeCount2++;
									 if(type1.equals(resultPageFanTypeCount2.getString("type")))
									 {
										 //int typeCount2 = resultPageFanTypeCount2.getInt(2);//we are not using this typeCount attribute at the moment
										 typeCounter++;
										 break;
									 }
								 } 
							 }
							 double typeBasedSimRatio1 = (double)typeCounter/pageFanTypeCount1;
							 double typeBasedSimRatio2 = (double)typeCounter/pageFanTypeCount2;
							 // We are dividing to the actual user's page_fan page count to make the similarity more personal
							 similarityRatio1 = (double)((usrCounter/resultPageFanCount)*0.6)+((typeBasedSimRatio1)*0.4);
							 similarityRatio2 = (double)((usrCounter/resultPageFanCount3)*0.6)+((typeBasedSimRatio2)*0.4);
							 Statement st7 = db.getCon().createStatement();
							 st7.executeUpdate("INSERT INTO friendshipratedetailed (uid1,uid2,rating) VALUES ('"
									 +uid1+"','"
									 +uid2+"',"
									 +similarityRatio1+")");
							 System.out.println("Similarity Between "+uid1+" and "+uid2+" is "+similarityRatio1);
							 st7.executeUpdate("INSERT INTO friendshipratedetailed (uid1,uid2,rating) VALUES ('"
									 +uid2+"','"
									 +uid1+"',"
									 +similarityRatio2+")");
						}
					}else{
							System.out.println("There is already a tuple for "+uid1+" and "+uid2);
					}
				}
			}
		 }
		 System.out.println("End of Calculation");
	}
	/*********************************************************************************
	 * This method calculates how many page_fan preference is inside the DaKick DB 
	 *********************************************************************************/
	public static void calculatePreferenceRatio() throws SQLException 
	{
		//Gathering information about each preference about page_fan likes
		Statement st1 = db.getCon().createStatement();
		ResultSet result = st1.executeQuery("SELECT DISTINCT name, page_fan_detailed.type  FROM Page,page_fan_detailed WHERE Page.page_id = page_fan_detailed.Page_id");
	    float  matchCounter = 0, preferenceCounter = 0,typeCounter = 0;
		 //For each page_fan preference in Facebook Network
		 while(result.next())
		 {
			 String page_name =  result.getString("name");
			 //Query is looking for exact matches with the help of free text indexing
			 String queryString = "SELECT DISTINCT ?anyMatch WHERE {" +
			 		"?anyMatch fti:match '" + page_name.toString() + "'." +
			 		"}";
				 AGQuery sparql = AGQueryFactory.create(queryString);
				 QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
				 try{
					 com.hp.hpl.jena.query.ResultSet queryResults = qe.execSelect();
					 preferenceCounter++;
					 if(queryResults.hasNext())
					 {
						 matchCounter ++;
						 //QuerySolution queryResult = queryResults.next();
					 }else{
						 String type = result.getString("type");
						 String queryStringType = "SELECT DISTINCT ?anyTypeMatch WHERE {" +
						 		"?anyTypeMatch fti:match '"+ type.toString() + "'."+
								 "}";
						 AGQuery sparqlType = AGQueryFactory.create(queryStringType);
						 QueryExecution qeType = AGQueryExecutionFactory.create(sparqlType, model);
						 com.hp.hpl.jena.query.ResultSet typeQueryResults = qeType.execSelect();
						 if(typeQueryResults.hasNext())
						 {
							 typeCounter++;
						 }
					 }
				 }finally{
					 qe.close();
				 } 					 
		 }
		 System.out.println("Total Preference Value : "+preferenceCounter);
		 System.out.println("Total Exact Match Value : "+matchCounter);
		 System.out.println("Total Type Match Value : "+typeCounter);
		 System.out.println("End of Calculation ratio of success is %"+ (matchCounter/preferenceCounter)*100);
		 System.out.println("End of Calculation type ratio of success is %"+ ((matchCounter+typeCounter)/preferenceCounter)*100);
	}
	/*********************************************************************************
	 * This method calculates how many page_fan preference is inside the DBpedia 
	 *********************************************************************************/
	public static void calculatePreferenceRatioDBPedia() throws SQLException 
	{
		//Gathering information about each preference about page_fan likes
		Statement st1 = db.getCon().createStatement();
		ResultSet result = st1.executeQuery("SELECT DISTINCT name, page_fan_detailed.type  FROM Page,page_fan_detailed WHERE Page.page_id = page_fan_detailed.Page_id");
	    float  matchCounter = 0, multiMatchCounter=0, preferenceCounter = 0,typeCounter = 0;
	    int page_number = 0; 
	    //For each page_fan preference in Facebook Network
		 while(result.next())
		 {
			 preferenceCounter++;
			 System.out.println("Calculation Result");
			 System.out.println("Total Preference Value : "+preferenceCounter);
			 System.out.println("Total Exact Match Value : "+matchCounter);
			 System.out.println("Total Type Match Value : "+typeCounter);
			 System.out.println("--------------------------------------");
			 //String page_name =  result.getString("name").replaceAll("\\s+","");
			 String page_name =  result.getString("name").replaceAll("[^\\w\\s]","");
			 if(page_name.equals("Rihanna")){
				 System.out.println("Whaatttt");
			 }
			 if(!page_name.equals(null)&&!page_name.isEmpty()&&!page_name.equals("")&&!page_name.equals(" "))
			 {
				 
				 System.out.println("Number "+ page_number +" Page Name is "+page_name);
				 page_number++;
				 String[] parts_name = page_name.split("[\\s+]");
				 for(int i = 0; i < parts_name.length;i++)
				 {
					 multiMatchCounter=0;
					 if(!parts_name[i].isEmpty()&&!parts_name[i].equals(" ")&&!parts_name[i].equals(null)&&!parts_name[i].equals("")&&!parts_name[i].equals("AND")&&!parts_name[i].equals("OR"))
					 {
						 System.out.print(parts_name[i]+" ");
						 //Query is looking for exact matches with the help of free text indexing
						 String queryString ="PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#> " +
						 		"PREFIX dcterms: <http://purl.org/dc/terms/>" +
								 "SELECT DISTINCT ?name WHERE {" +
						 		"?name <http://www.w3.org/2000/01/rdf-schema#label> ?nameLabel. " +
						 		"?nameLabel <bif:contains> '"+ parts_name[i]+"' ."+
						 		"?name <http://purl.org/dc/terms/subjects> ?sub." +
						 		//"FILTER(CONTAINS(?nameLabel, '"+page_name.toString()+"'))."+
						 		"}";
						Query query = QueryFactory.create(queryString);
						QueryExecution qexec = QueryExecutionFactory.sparqlService("http://dbpedia.org/sparql", query);
						
						com.hp.hpl.jena.query.ResultSet dbpediaResults = qexec.execSelect();
						
						if(dbpediaResults.hasNext())
						{
							multiMatchCounter ++;
						}
					 }
				 }
				 System.out.println();
				 matchCounter += multiMatchCounter/parts_name.length;
				 if(multiMatchCounter == 0)
				 {
					 
					int multiTypeCounter = 0;
					String type = result.getString("type").replaceAll("[^\\w\\s]","");
					if(!type.equals(null)&&!type.isEmpty()&&!type.equals("")&&!type.equals(" "))
					{
						String[] parts = type.split("[\\W]");
						for(int i1 = 0; i1 < parts.length;i1++)
						{
							if(!parts[i1].isEmpty()&&!parts[i1].equals(" ")&&!parts[i1].equals(null)&&!parts[i1].equals("")&&!parts[i1].equals("AND")&&!parts[i1].equals("OR"))
							{
								System.out.print(parts[i1]);
								if(parts[i1].equals(""))
									System.out.print("");
								String queryStringType = "PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#> " +
								 		"PREFIX dcterms: <http://purl.org/dc/terms/>" +
										"SELECT DISTINCT ?name WHERE {" +
										"?name <http://www.w3.org/2000/01/rdf-schema#label> ?nameLabel. " +
										"?nameLabel <bif:contains> '"+ parts[i1]+"' ."+
										"?name <http://purl.org/dc/terms/subject> ?sub." +
										//"FILTER(CONTAINS(?nameLabel, '"+type.toString()+"'))."+
										"}";
								Query typeQuery = QueryFactory.create(queryStringType);
								QueryExecution typeQexec = QueryExecutionFactory.sparqlService("http://dbpedia.org/sparql", typeQuery);
								com.hp.hpl.jena.query.ResultSet typeQueryResults = typeQexec.execSelect();
								if(typeQueryResults.hasNext())
								{
									
									multiTypeCounter++;
								}
							}
						}
						System.out.println();	
						typeCounter += multiTypeCounter/parts.length;
					}
				 }
			 }	
		 }
		 
		 System.out.println("Total Preference Value : "+preferenceCounter);
		 System.out.println("Total Exact Match Value : "+matchCounter);
		 System.out.println("Total Type Match Value : "+typeCounter);
		 System.out.println("End of Calculation ratio of success is %"+ (matchCounter/preferenceCounter)*100);
		 System.out.println("End of Calculation type ratio of success is %"+ ((matchCounter+typeCounter)/preferenceCounter)*100);
	}
}
