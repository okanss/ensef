package com.facebook.statistics;

import java.sql.SQLException;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.List;

import org.json.JSONException;
import org.json.JSONObject;

import com.facebook.similarity.FillDatabase;

public class seperatePreferences {
	private static FillDatabase db;
	public static String clearLanguageChars(String str) {
		  String ret = str;
			char[] turkishChars = new char[] {0x131, 0x130, 0xFC, 0xDC, 0xF6, 0xD6, 0x15F, 0x15E, 0xE7, 0xC7, 0x11F, 0x11E,'�','�','�','�','�','�','�','�','�','�','�','�','�','�',0x111,0x0438,0x0454,0x00F8,0x00C2,0x00C0,0x00C1,0x00C5,0x0160,0x0161};
			char[] englishChars = new char[] {'i', 'I', 'u', 'U', 'o', 'O', 's', 'S', 'c', 'C', 'g', 'G','a','a','b','e','e','e','u','u','u','i','i','a','a','o','D','N','e','o','A','A','A','A','S','s'};
			for (int i = 0; i < turkishChars.length; i++) {
				ret = ret.replaceAll(new String(new char[]{turkishChars[i]}), new String(new char[]{englishChars[i]}));
			}
			return ret;
		}
	public static void main(String[] args) {
		try {
			db = new FillDatabase();
			java.sql.Statement st2 = db.getCon().createStatement();
//			String queryAll = "SELECT * FROM user WHERE sports != \"\" || interests != \"\" || music != \"\" || movies != \"\" || tv != \"\";";
//			String queryInterest = "SELECT * FROM user WHERE interests != \"\";";
//			String queryMusic= "SELECT * FROM user WHERE music != \"\";";
//			String queryMovie= "SELECT * FROM user WHERE movies != \"\";";
//			String queryTV= "SELECT * FROM user WHERE tv != \"\";";
			String querySport= "SELECT * FROM user WHERE sports != \"\";";
			java.sql.ResultSet ResultSet = st2.executeQuery(querySport);
			int count = 0;
			while(ResultSet.next())
			{
				 String uid = ResultSet.getString("uid");
				 String name  = ResultSet.getString("name");
//				 String interest = ResultSet.getString("interests");
//				 String movies = ResultSet.getString("movies");
//				 String music = ResultSet.getString("music");
//				 String tv = ResultSet.getString("tv");
				 String sports = ResultSet.getString("sports");
				 System.out.println(++count+")"+name);
				 /*
				 List<String> interestArray = Arrays.asList(interest.split(", "));
				 for(String interestNode:interestArray)
				 {
					 System.out.println(interestNode);
					 if(interestNode != "")
					 {
						 java.sql.Statement updateStatement = db.getCon().createStatement();
						 String insertString = "INSERT INTO user_interest (uid,interest) VALUES ('"+uid+"','"+Normalizer.normalize(interestNode,Normalizer.Form.NFD).replaceAll("[^\\p{ASCII}]", "")+"')";
						 updateStatement.execute(insertString);
					 }	 
				 }
				 
				 List<String> moviesArray = Arrays.asList(movies.split(", "));
				 for(String moviesNode:moviesArray)
				 {
					 System.out.println(moviesNode);
					 if(moviesNode != "")
					 {
						 java.sql.Statement updateStatement = db.getCon().createStatement();
						 String insertString = "INSERT INTO user_movies (uid,movie_title) VALUES ('"+uid+"','"+Normalizer.normalize(moviesNode,Normalizer.Form.NFD).replaceAll("[^\\p{ASCII}]", "")+"')";
						 updateStatement.execute(insertString);
					 }	 
				 }
				 
				 List<String> musicArray = Arrays.asList(music.split(", "));
				 for(String musicNode:musicArray)
				 {
					 System.out.println(musicNode);
					 if(musicNode != "")
					 {
						 java.sql.Statement updateStatement = db.getCon().createStatement();
						 String insertString = "INSERT INTO user_music (uid,music_title) VALUES ('"+uid+"','"+Normalizer.normalize(musicNode,Normalizer.Form.NFD).replaceAll("[^\\p{ASCII}]", "")+"')";
						 updateStatement.execute(insertString);
					 }	 
				 }
				*/
				List<String> sportsArray;
				if(sports.startsWith("["))
				{
					//sports = sports.substring(1,sports.length()-1);
					//sportsArray = Arrays.asList(sports.split("},"));
					//for(String sportNodeJSON:sportsArray)
					//{
						JSONObject result;
						try {
							result = new JSONObject(sports);
							for(int i = 0; i < result.length();i++)
			                {
			                	String sportNode;
								try {
									sportNode = result.getString("name");
									java.sql.Statement updateStatement = db.getCon().createStatement();
									String insertString = "INSERT INTO user_sports (uid,sports_name) VALUES ('"+uid+"','"+Normalizer.normalize(sportNode,Normalizer.Form.NFD).replaceAll("[^\\p{ASCII}]", "")+"')";
									updateStatement.execute(insertString);
								} catch (JSONException e) {
									e.printStackTrace();
								}	
			                }
						} catch (JSONException e1) {
							e1.printStackTrace();
						} //Convert String to JSON Object
					//}
	                
				}else {
					sportsArray = Arrays.asList(sports.split(","));
					for(String sportNode:sportsArray)
					{
						 System.out.println(sportNode);
						 if(sportNode != ""&&sportNode != "[]")
						 {
							 java.sql.Statement updateStatement = db.getCon().createStatement();
							 String insertString = "INSERT INTO user_sports (uid,sports_name) VALUES ('"+uid+"','"+Normalizer.normalize(sportNode,Normalizer.Form.NFD).replaceAll("[^\\p{ASCII}]", "")+"')";
							 updateStatement.execute(insertString);
						 }	 
					}
				}
				 /*
				 List<String> tvArray = Arrays.asList(tv.split(", "));
				 for(String tvNode:tvArray)
				 {
					 System.out.println(tvNode);
					 if(tvNode != "")
					 {
						 java.sql.Statement updateStatement = db.getCon().createStatement();
						 String insertString = "INSERT INTO user_tv (uid,TV_title) VALUES ('"+uid+"','"+clearLanguageChars(tvNode)+"')";
						 updateStatement.execute(insertString);
					 }	 
				 }
				 */
				 //String[] interestsArray = interest.split("\\s*,\\s*");
				 //String[] moviesArray = movies.split("\\s*,\\s*");
				 //String[] musicArray = music.split("\\s*,\\s*");
				 //String[] tvArray = tv.split("\\s*,\\s*");
				 //String[] sportsArray = sports.split("\\s*,\\s*");
				 //java.sql.Statement updateStatement = db.getCon().createStatement();
				 /*
						 String insertString = "INSERT INTO preference_similarity (uid1,uid2,simValue) VALUES ('"+
					simP1.getPerson1().toString()+"','"+simP1.getPerson2().toString()+"',"+simP1.getSimilarityValue()+")";
				 updateStatement.execute(insertString);
				 */
			}
				
		} catch (ClassNotFoundException e) {
			e.printStackTrace();
		} catch (SQLException e) {
			e.printStackTrace();
		}
	}

}
