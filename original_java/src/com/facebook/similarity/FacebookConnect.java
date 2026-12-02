package com.facebook.similarity;

import static java.lang.System.out;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import com.facebook.GraphReader;
import com.facebook.GraphReader.FqlFriend;
import com.facebook.GraphReader.FqlFriendPageFans;
import com.facebook.GraphReader.FqlFriendURLLikes;
import com.facebook.GraphReader.FqlPage;
import com.facebook.GraphReader.FqlUser;
import com.restfb.Connection;
import com.restfb.DefaultFacebookClient;
import com.restfb.FacebookClient;
import com.restfb.types.Page;
import com.restfb.types.User;

public class FacebookConnect {
	String accessTokenFriend = "REDACTED";
	/*AccessToken accessToken =
			  new DefaultFacebookClient().obtainExtendedAccessToken("REDACTED",
			    "REDACTED", accessTokenFriend);
	FacebookClient fbClient = new DefaultFacebookClient(accessToken.getAccessToken());
	*/
	FacebookClient fbClient = new DefaultFacebookClient(accessTokenFriend);
	FillDatabase db;
	public FacebookConnect() throws ClassNotFoundException, SQLException
	{
		db = new FillDatabase();
	}
	public boolean getUserTable() throws SQLException
	{
		List<FqlUser> userTable = new ArrayList<FqlUser>();
		out.println("* FQL Query for User Table *");

		//Get all friends
		 userTable = fbClient
					.executeFqlQuery(
							"SELECT uid, name,interests,movies,music,profile_url,sports,tv FROM user WHERE uid = me() OR uid IN (SELECT uid2 FROM friend WHERE uid1 = me())",
							FqlUser.class);
		 for(FqlUser usr:userTable)
		 {
			 Statement st = db.getCon().createStatement();
			 st.executeUpdate("INSERT INTO user (uid,name,interests,movies,music,profile_url,sports,tv) VALUES ("
					 							+usr.getUid()+",'"
					 							+usr.getName().replace("'", " ")+"','"
					 							+usr.getInterests().replace("'", " ")+"','"
					 							+usr.getMovies().replace("'", " ")+"','"
					 							+usr.getMusic().replace("'", " ")+"','"
					 							+usr.getProfile_url().replace("'", " ")+"','"
					 							+usr.getSports().replace("'", " ")+"','"
					 							+usr.getTv().replace("'", " ")+"')");
			 out.println("1 row affected");
			 
		 }		
		return true;
	}
	public boolean getUserTableWithFoF() throws SQLException
	{
		// I am not using getFriendList here because this method only restricted for my friends
		List<FqlFriend> friendsTable = new ArrayList<GraphReader.FqlFriend>();
		out.println("* FQL Query for Friends Table *");
		//Get all page_fan pages
		friendsTable = fbClient.executeFqlQuery("SELECT uid1, uid2 FROM friend WHERE uid1 = me()",
				FqlFriend.class);
		for(FqlFriend friend:friendsTable)
		{
			
			List<FqlUser> userTable = new ArrayList<GraphReader.FqlUser>();
			try
			{
				//Get all friends of my friends, if there is no friends or not shared this gives an exception we must caught
				userTable = fbClient
							.executeFqlQuery(
									"SELECT uid, name,interests,movies,music,profile_url,sports,tv FROM user WHERE uid = "+ friend.getUid2() +" OR uid IN (SELECT uid2 FROM friend WHERE uid1 = "+ friend.getUid2() +")",
									FqlUser.class);
				 for(FqlUser usr:userTable)
				 {
					 try
					 {
						 Statement st = db.getCon().createStatement();
						 st.executeUpdate("INSERT INTO user (uid,name,interests,movies,music,profile_url,sports,tv) VALUES ("
							 							+usr.getUid()+",'"
							 							+usr.getName().replace("'", " ")+"','"
							 							+usr.getInterests().replace("'", " ")+"','"
							 							+usr.getMovies().replace("'", " ")+"','"
							 							+usr.getMusic().replace("'", " ")+"','"
							 							+usr.getProfile_url().replace("'", " ")+"','"
							 							+usr.getSports().replace("'", " ")+"','"
							 							+usr.getTv().replace("'", " ")+"')");
						 out.println("1 row affected");
					 }catch(SQLException sqlE)
					 {
						 out.println("Friend of "+friend.getUid2()+" has already on the list friends");
					 }
					 
				 }
			}catch(Exception e)
			{
				out.println("Friend "+friend.getUid2()+" has no friends");
			}
		}
		return true;
	}
	//This method is revised in order to get the Facebook demographic data. 
	//Education and work is a JSON list. This is why FQL Query is changed.
	public boolean getUserTableNewWithFoF() throws SQLException
	{
		// I am not using getFriendList here because this method only restricted for my friends
		List<FqlFriend> friendsTable = new ArrayList<GraphReader.FqlFriend>();
		out.println("* FQL Query for Friends Table *");
		//Get all page_fan pages
		friendsTable = fbClient.executeFqlQuery("SELECT uid1, uid2 FROM friend WHERE uid1 = me()",
				FqlFriend.class);
		for(FqlFriend friend:friendsTable)
		{
			
			List<FqlUser> userTable = new ArrayList<GraphReader.FqlUser>();
			try
			{
				//Get all friends of my friends, if there is no friends or not shared this gives an exception we must caught
				userTable = fbClient
							.executeFqlQuery(
									"SELECT uid, name, about_me, birthday_date, books,education, political, religion, work FROM user WHERE uid = "+ friend.getUid2() +" OR uid IN (SELECT uid2 FROM friend WHERE uid1 = "+ friend.getUid2() +")",
									FqlUser.class);
				 for(FqlUser usr:userTable)
				 {
					 try
					 {
						 Statement st = db.getCon().createStatement();
						 st.executeUpdate("INSERT INTO user (uid,name,age,gender,education,occupation,political,religion,about_me) VALUES ("
							 							+usr.getUid()+",'"
							 							+usr.getName().replace("'", " ")+"','"
							 							+usr.getBirthday().replace("'", " ")+"','"
							 							+usr.getGender().replace("'", " ")+"','"
							 							+usr.getEducation().toString().replace("'", " ")+"','"
							 							+usr.getOccupation().toString().replace("'", " ")+"','"
							 							+usr.getPolitical().replace("'", " ")+"','"
							 							+usr.getAbout_me().replace("'", " ")+"')");
						 out.println("1 row affected");
					 }catch(SQLException sqlE)
					 {
						 out.println("Friend of "+friend.getUid2()+" has already on the list friends");
					 }
					 
				 }
			}catch(Exception e)
			{
				out.println(e.toString());
				out.println("Friend "+friend.getUid2()+" has no friends");
			}
		}
		return true;
	}
	
	//This method is revised in order to get the Facebook demographic data. 
	//Education and work is a JSON list. This is why FQL Query is changed.
	public boolean getUserTableGraphAPIWithFoF() throws SQLException
	{
		User user = fbClient.fetchObject("me", User.class);
		Page page = fbClient.fetchObject("cocacola", Page.class);

		out.println("User name: " + user.getName());
		out.println("Page likes: " + page.getLikes());
		Connection<User> myFriends = fbClient.fetchConnection("me/friends", User.class);

		out.println("Count of my friends: " + myFriends.getData().size());
		
		for (List<User> friends : myFriends)
		  for (User friend : friends)
		  {
			  out.println("Friend: " + friend.getName());
			  /* Connection<User> friendOfAFriends = fbClient.fetchConnection(friend.getId().toString()+"/friends", User.class);
			  for (List<User> friendsOfAfriend : friendOfAFriends)
				  for (User foaf : friendsOfAfriend)
				  {
					  out.println("Friend Of A Friend: " + foaf.getName());
				  }
				  */
		  	  try
			  {
		  		  Statement st = db.getCon().createStatement();
		  		  st.executeUpdate("INSERT INTO user_new (uid,name,birthday,gender,education,occupation,political,religion,about_me,hometown) VALUES ("
					 							+friend.getId()+",'"
					 							+friend.getName().replace("'", " ")+"','"
					 							+friend.getBirthday()+"','"
					 							+friend.getGender()+"','"
					 							+friend.getEducation().toString()+"','"
					 							+friend.getWork().toString()+"','"
					 							+friend.getPolitical()+"','"
					 							+friend.getReligion()+"','"
					 							+friend.getAbout()+"','"
					 							+friend.getHometownName()+"')");
				 out.println("1 row affected");
			 }catch(SQLException sqlE)
			 {
				 out.println(sqlE.toString());
			 }
			  
		  }
		/*
		// I am not using getFriendList here because this method only restricted for my friends
		List<FqlFriend> friendsTable = new ArrayList<GraphReader.FqlFriend>();
		out.println("* FQL Query for Friends Table *");
		//Get all page_fan pages
		friendsTable = fbClient.executeFqlQuery("SELECT uid1, uid2 FROM friend WHERE uid1 = me()",
				FqlFriend.class);
		for(FqlFriend friend:friendsTable)
		{
			
			List<FqlUser> userTable = new ArrayList<GraphReader.FqlUser>();
			try
			{
				//Get all friends of my friends, if there is no friends or not shared this gives an exception we must caught
				userTable = fbClient
							.executeFqlQuery(
									"SELECT uid, name, about_me, birthday_date, books,education, political, religion, work FROM user WHERE uid = "+ friend.getUid2() +" OR uid IN (SELECT uid2 FROM friend WHERE uid1 = "+ friend.getUid2() +")",
									FqlUser.class);
				 for(FqlUser usr:userTable)
				 {
					 try
					 {
						 Statement st = db.getCon().createStatement();
						 st.executeUpdate("INSERT INTO user (uid,name,age,gender,education,occupation,political,religion,about_me) VALUES ("
							 							+usr.getUid()+",'"
							 							+usr.getName().replace("'", " ")+"','"
							 							+usr.getBirthday().replace("'", " ")+"','"
							 							+usr.getGender().replace("'", " ")+"','"
							 							+usr.getEducation().toString().replace("'", " ")+"','"
							 							+usr.getOccupation().toString().replace("'", " ")+"','"
							 							+usr.getPolitical().replace("'", " ")+"','"
							 							+usr.getAbout_me().replace("'", " ")+"')");
						 out.println("1 row affected");
					 }catch(SQLException sqlE)
					 {
						 out.println("Friend of "+friend.getUid2()+" has already on the list friends");
					 }
					 
				 }
			}catch(Exception e)
			{
				out.println(e.toString());
				out.println("Friend "+friend.getUid2()+" has no friends");
			}
		} */
		return true;
	}
	public boolean getUserInterestTables()
	{
		// I am not using getFriendList here because this method only restricted for my friends
			List<FqlFriend> friendsTable = new ArrayList<GraphReader.FqlFriend>();
			out.println("* FQL Query for Friends Table *");
			//Get all page_fan pages
			friendsTable = fbClient.executeFqlQuery("SELECT uid1, uid2 FROM friend WHERE uid1 = me()",
					FqlFriend.class);
			for(FqlFriend friend:friendsTable)
			{
				
				List<FqlUser> userTable = new ArrayList<GraphReader.FqlUser>();
				try
				{
					//Get all friends of my friends, if there is no friends or not shared this gives an exception we must caught
					userTable = fbClient
								.executeFqlQuery(
										"SELECT uid, name,interests,movies,music,profile_url,sports,tv FROM user WHERE uid = "+ friend.getUid2() +" OR uid IN (SELECT uid2 FROM friend WHERE uid1 = "+ friend.getUid2() +")",
										FqlUser.class);
					 for(FqlUser usr:userTable)
					 {
						 try
						 {
							 Statement st = db.getCon().createStatement();
							 String [] interests = usr.getInterests().split(",");
							 if((interests.length != 1)&&(interests[0] != "" ))
							 {
								 for(int i = 0; i < interests.length;i++)
								 {
									 st.executeUpdate("INSERT INTO user_interest (uid,interest) VALUES ('"+usr.getUid()+"','"+interests[i]+"')");
									 //out.println("1 row affected");
								 }
								 
							 }
							 String [] movies = usr.getMovies().split(",");
							 if((movies.length != 1)&&(movies[0] != "" ))
							 {
								 for(int i = 0; i < movies.length;i++)
								 {
									 st.executeUpdate("INSERT INTO user_movies (user_id,movies_title) VALUES ('"+usr.getUid()+"','"+movies[i]+"')");
									 //out.println("1 row affected");
								 }
								 
							 }
							 String [] musics = usr.getMusic().split(",");
							 if((musics.length != 1)&&(musics[0] != "" ))
							 {
								 for(int i = 0; i < musics.length;i++)
								 {
									 st.executeUpdate("INSERT INTO user_music (uid,music_title) VALUES ('"+usr.getUid()+"','"+musics[i]+"')");
									 //out.println("1 row affected");
								 }
								 
							 }
							 /*
							 String [] sports = usr.getSports().split(",");
							 if((sports.length != 1)&&(sports[0] != "" ))
							 {
								 for(int i = 0; i < sports.length;i++)
								 {
									 st.executeUpdate("INSERT INTO user_movies (uid,sports_name) VALUES ('"+usr.getUid()+"','"+sports[i]+"')");
									 //out.println("1 row affected");
								 }
								 
							 }*/
							 String [] TV = usr.getTv().split(",");
							 if((TV.length != 1)&&(TV[0] != "" ))
							 {
								 for(int i = 0; i < TV.length;i++)
								 {
									 st.executeUpdate("INSERT INTO user_tv(uid,TV_title) VALUES ('"+usr.getUid()+"','"+TV[i]+"')");
									 //out.println("1 row affected");
								 }
								 
							 }
						 }catch(SQLException sqlE)
						 {
							 //out.println("Friend of "+friend.getUid2()+" has already on the list friends");
						 }
						 
					 }
				}catch(Exception e)
				{
					//out.println("Friend "+friend.getUid2()+" has no friends");
				}
			}
			return true;
	}
	public boolean getCheckIns()
	{
		return false;
		
	}
	public boolean getURLLikes() throws SQLException {
		List<FqlFriendURLLikes> urlLikeTable = new ArrayList<FqlFriendURLLikes>();
		out.println("* FQL Query for URL Like Table *");
		Statement st = db.getCon().createStatement();
		ResultSet allFriends = st.executeQuery("SELECT profile_url,uid FROM user LIMIT 1000 OFFSET 7000");
		while(allFriends.next())
		{
			String uid = allFriends.getString("uid");
			String profile_url = allFriends.getString("profile_url");
			try{
				//Get all friends
				urlLikeTable = fbClient
							.executeFqlQuery(
									"SELECT user_id, url FROM url_like WHERE user_id = "+uid,
									FqlFriendURLLikes.class);
				 for(FqlFriendURLLikes usr:urlLikeTable)
				 {
					 try{
						 Statement st2 = db.getCon().createStatement();
						 st2.executeUpdate("INSERT INTO url_like (url,uid) VALUES ('"
							 							+usr.getUrl()+"','"
							 							+usr.getUserId()+"')");
						 //out.println("1 row affected");
					 }catch(SQLException sqlE){
						 out.println(sqlE.toString());
					 }
				 }
			}catch(Exception e)
			{
				out.println(profile_url + " has no url likes");
			}
		}
		return true;
	}
	public boolean getURLLikesDetailed() throws SQLException {
		List<FqlFriendURLLikes> urlLikeTable = new ArrayList<FqlFriendURLLikes>();
		out.println("* FQL Query for URL Like Table *");

		//Get all friends
		urlLikeTable = fbClient
					.executeFqlQuery(
							"SELECT user_id, url FROM url_like WHERE user_id = me() OR user_id IN (SELECT uid2 FROM friend WHERE uid1 = me())",
							FqlFriendURLLikes.class);
		 for(FqlFriendURLLikes usr:urlLikeTable)
		 {
			 Statement st = db.getCon().createStatement();
			 st.executeUpdate("INSERT INTO url_like_detailed (url,uid) VALUES ('"
					 							+usr.getUrl()+"','"
					 							+usr.getUserId()+"')");
			 out.println("1 row affected");
			 try{
				 //Get usr's friends from DB with only uid1 equals the user, later this can be tried with uid2 too
				 ResultSet friendsOfusr = st.executeQuery("SELECT url1, url2 FROM friend WHERE url1 = "+usr.getUserId());
				 while(friendsOfusr.next())
				 {
					String usr_uid = friendsOfusr.getString("url2"); 
					 List<FqlFriendURLLikes> urlFriendsTable = fbClient.executeFqlQuery("SELECT user_id, url FROM url_like WHERE uid = "+usr_uid,
							FqlFriendURLLikes.class);
					for(FqlFriendURLLikes friendsFriend : urlFriendsTable)
					{
						//This must give a loop of people network
						st.executeUpdate("INSERT INTO url_like_detailed (url,uid) VALUES('" +
									friendsFriend.getUrl()+"','" +
									friendsFriend.getUserId()+"'");
						out.println("1 row affected");
					}
				 }
				 }catch(Exception e)
				{
					out.println("Friend "+usr.getUserId()+" has no friends with URL_Likes");
				}
		 }
		
		return true;
	}
	public boolean getPageFan() throws SQLException {
		List<FqlFriendPageFans> pageFansTable = new ArrayList<GraphReader.FqlFriendPageFans>();
		out.println("* FQL Query for Page Fan Table *");
		//Get all page_fan pages
		pageFansTable = fbClient.executeFqlQuery("SELECT created_time,page_id,profile_section,type,uid FROM page_fan " +
				"WHERE uid = me() OR uid IN (SELECT uid2 FROM friend WHERE uid1 = me())",
				FqlFriendPageFans.class);
		for(FqlFriendPageFans page:pageFansTable)
		{
			Statement st = db.getCon().createStatement();
			st.executeUpdate("INSERT INTO page_fan (Page_id,created_time,profile_section,type,uid) VALUES('" +
							page.getPage_id()+"','" +
							page.getCreated_time()+"','" +
							page.getProfile_section()+"','" +
							page.getType()+"','" +
							page.getUid()+"')");
			out.println("1 row affected");
		}
		return true;
		
	}
	public void getPageFanFromDB() throws SQLException
	{
		int exceptionCount=0;
		out.println("*SQL Query for User Table ");
		Statement st = db.getCon().createStatement();
		ResultSet result = st.executeQuery("SELECT * FROM user");
		while(result.next())
		{
			String uid2 =  result.getString("uid");
			List<FqlFriendPageFans> pageFansTable = new ArrayList<GraphReader.FqlFriendPageFans>();
			List<FqlPage> pageTable = new ArrayList<GraphReader.FqlPage>();
			out.println("* FQL Query for Page Fan Table *");
			try{
				//Get all page_fan pages
				pageFansTable = fbClient.executeFqlQuery("SELECT created_time,page_id,profile_section,type,uid FROM page_fan " +
						"WHERE uid ="+uid2,FqlFriendPageFans.class);
	
				for(FqlFriendPageFans page:pageFansTable)
				{
					try{
						Statement st2 = db.getCon().createStatement();
						st2.executeUpdate("INSERT INTO page_fan_detailed2 (Page_id,created_time,profile_section,type,uid) VALUES('" +
										page.getPage_id()+"','" +
										page.getCreated_time()+"','" +
										page.getProfile_section()+"','" +
										page.getType()+"','" +
										page.getUid()+"')");
						out.println("page_fan table: 1 row affected");
						pageTable = fbClient.executeFqlQuery("SELECT page_id,about, categories, description, name, page_url, type FROM page " +
								"WHERE page_id ="+page.getPage_id(),FqlPage.class);
						for(FqlPage pageInfo:pageTable)
						{
							try{
								Statement st3 = db.getCon().createStatement();
								st3.executeUpdate("INSERT INTO Page (page_id,about,categories,description,name,page_url,type) VALUES('"+
										pageInfo.getPage_id()+"','"+
										pageInfo.getAbout().replaceAll("[\'-+.^:,]","")+"','"+
										pageInfo.getCategories().replaceAll("[\'-+.^:,]","")+"','"+
										pageInfo.getDescription().replaceAll("[\'-+.^:,]","")+"','"+
										pageInfo.getName().replaceAll("[\'-+.^:,]","")+"','"+
										pageInfo.getPage_url()+"','"+
										pageInfo.getType()+"')");
							}catch(SQLException sqlE)
							{
								exceptionCount++;
								out.println("Error: "+sqlE.toString()+"\n Page "+page.getUid()+" has no information");
							}
						}
					}catch(SQLException sqlE)
					{
						out.println("Error in page_fan insert : "+sqlE.toString());
						out.println("Friend"+uid2+" with "+page.getPage_id()+" is already in DB");
					}
				}
			}catch(Exception e)
			{
				out.println("Error in user page_fan query : "+e.toString());
				out.println("Friend "+uid2+" has no page_fan information");
			}
		}
		out.println("Exception Count = "+exceptionCount);
	}
	public boolean getOnlyFriendsNetwork() throws SQLException {
		// I am not using getFriendList here because this method only restricted for my friends
		List<FqlFriend> friendsTable = new ArrayList<GraphReader.FqlFriend>();
		out.println("* FQL Query for Friends Table *");
		//Get all page_fan pages
		friendsTable = fbClient.executeFqlQuery("SELECT uid1, uid2 FROM friend WHERE uid1 = me()",
				FqlFriend.class);
		for(FqlFriend friend:friendsTable)
		{
			Statement st = db.getCon().createStatement();
			st.executeUpdate("INSERT INTO friendOnly (uid1,uid2) VALUES('" +
							friend.getUid1()+"','" +
							friend.getUid2()+"')");
			out.println("1 row affected");
		}
		return true;
	}
	public boolean getFriendsNetwork() throws SQLException {
		// I am not using getFriendList here because this method only restricted for my friends
		List<FqlFriend> friendsTable = new ArrayList<GraphReader.FqlFriend>();
		out.println("* FQL Query for Friends Table *");
		//Get all page_fan pages
		friendsTable = fbClient.executeFqlQuery("SELECT uid1, uid2 FROM friend WHERE uid1 = me()",
				FqlFriend.class);
		for(FqlFriend friend:friendsTable)
		{
			Statement st = db.getCon().createStatement();
			st.executeUpdate("INSERT INTO friend (uid1,uid2) VALUES('" +
							friend.getUid1()+"','" +
							friend.getUid2()+"')");
			out.println("1 row affected");
			try{
				List<FqlFriend> friendsFriendsTable = fbClient.executeFqlQuery("SELECT uid1, uid2 FROM friend WHERE uid1 = "+friend.getUid2(),
						FqlFriend.class);
				for(FqlFriend friendsFriend : friendsFriendsTable)
				{
					st.executeUpdate("INSERT INTO friend (uid1,uid2) VALUES('" +
								friendsFriend.getUid1()+"','" +
								friendsFriend.getUid2()+"')");
					out.println("1 row affected");
				}
			}catch(Exception e)
			{
				out.println("Friend "+friend.getUid2()+" has no friends");
			}
		}
		return true;
	}
	public boolean getFriendsNetworkwithDegree() throws SQLException {
		// I am not using getFriendList here because this method only restricted for my friends
		List<FqlFriend> friendsTable = new ArrayList<GraphReader.FqlFriend>();
		out.println("* FQL Query for Friends Table *");
		//Get all page_fan pages
		friendsTable = fbClient.executeFqlQuery("SELECT uid1, uid2 FROM friend WHERE uid1 = me()",
				FqlFriend.class);
		for(FqlFriend friend:friendsTable)
		{
			Statement st = db.getCon().createStatement();
			st.executeUpdate("INSERT INTO friendwithDegree (uid1,uid2,degree) VALUES('" +
							friend.getUid1()+"','" +
							friend.getUid2()+"'," +
									"1)");
			out.println("1 row affected");
			try{
				List<FqlFriend> friendsFriendsTable = fbClient.executeFqlQuery("SELECT uid1, uid2 FROM friend WHERE uid1 = "+friend.getUid2(),
						FqlFriend.class);
				for(FqlFriend friendsFriend : friendsFriendsTable)
				{
					//This must give a loop of people network
					st.executeUpdate("INSERT INTO friendwithDegree (uid1,uid2,degree) VALUES('" +
								friendsFriend.getUid1()+"','" +
								friendsFriend.getUid2()+"'," +
										"2)");
					out.println("1 row affected");
				}
			}catch(Exception e)
			{
				out.println("Friend "+friend.getUid2()+" has no friends");
			}
		}
		return true;
	}
}
