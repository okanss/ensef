package com.facebook;

import static java.lang.System.out;

import java.io.BufferedWriter;
import java.io.FileWriter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;
import java.util.function.ToLongFunction;

import com.facebook.GraphReader.FqlFriendBooks;
import com.facebook.GraphReader.FqlFriendLikedPages;
import com.facebook.GraphReader.FqlFriendLikes;
import com.facebook.GraphReader.FqlFriendMovies;
import com.facebook.GraphReader.FqlFriendMusic;
import com.facebook.GraphReader.FqlFriendPageFans;
import com.facebook.GraphReader.FqlFriendURLLikes;
import com.facebook.GraphReader.FqlLike;
import com.facebook.GraphReader.FqlUser;
import com.restfb.Connection;
import com.restfb.DefaultFacebookClient;
import com.restfb.FacebookClient;
import com.restfb.Parameter;
import com.restfb.types.Post;
import com.restfb.types.User;

public class QueryFB {

	/**
	 * @param args
	 */
	private static int LIMIT = 100;
	public static void main(String[] args) {
		String accessTokenFriend = "REDACTED";

		FacebookClient fbClient = new DefaultFacebookClient(accessTokenFriend);	
		//calculateUserSimilarityMatrixWithUserRemoval(fbClient);
		calculateUserLikePoolWithUserRemoval(fbClient);
	}
	private static double[][] calculateSimMatrix(FacebookClient fbClient,List<FqlUser> friendList)
	{
		
		double[][] simM = new double[LIMIT][LIMIT];
		double similarityRatio=0;
		int usrCounter=0;
		 //For each user
		 for(FqlUser usr:friendList)
		 { 
			 //Get the user's page likes
			  List<FqlFriendPageFans> userA = fbClient
					  .executeFqlQuery(
							"SELECT uid,page_id,type,profile_section FROM page_fan WHERE uid = "+usr.getUid(),
							FqlFriendPageFans.class);
			  int usr3Counter = 0;
			  for(FqlUser usr3:friendList)
			  {
				  int similarPageCount = 0;
				  //Get the next person's page likes
				  List<FqlFriendPageFans> userB = fbClient
						  .executeFqlQuery(
								"SELECT uid,page_id,type,profile_section FROM page_fan WHERE uid = "+usr3.getUid(),
								FqlFriendPageFans.class);
				  if(userA.size() == 0||userB.size() == 0)//I did not control the usr is usr3 so even if so it returns zero if she has no likes.
				  {
					  similarityRatio = 0;
				  }else{
					  if(usr.equals(usr3))
					  {
						  similarityRatio = 1.0;
					  }else{
						  for(FqlFriendPageFans userA_PageLike:userA)
						  {
							  for(FqlFriendPageFans userB_PageLike:userB)
							  {
								  if(userA_PageLike.getPage_id().equals(userB_PageLike.getPage_id()))
								  {
									  similarPageCount++;
								  }
							  }
						  }
						  similarityRatio = (double)similarPageCount/(userA.size());
					  }
					  //((ArrayList)simMatrix.get(simMatrix.indexOf(usr))).add(new ArrayList());
					  simM[usrCounter][usr3Counter] = similarityRatio;
				  //System.out.println("Writing similarity rating between "+usr.name+" and "+usr3.name+" is "+similarityRatio);
				  usr3Counter++;
				  }	  
			  }
			  usrCounter++;
		 }
		 return simM;
		
	}
	private static double[][] reCalculateSimMatrix(FacebookClient fbClient,List<FqlUser> friendList,double [][] simMatrix)
	{
		double similarityRatio=0;
		int usrCounter=0;
		//For each NEW user
		for(FqlUser usr:friendList)
		{ 
			if(usr.getUid() == "Delete")
			{
				//
			}
			 //Get the user's page likes
			  List<FqlFriendPageFans> userA = fbClient
					  .executeFqlQuery(
							"SELECT uid,page_id,type,profile_section FROM page_fan WHERE uid = "+usr.getUid(),
							FqlFriendPageFans.class);
			  int usr3Counter = 0;
			  for(FqlUser usr3:friendList)
			  {
				  int similarPageCount = 0;
				  //Get the next person's page likes
				  List<FqlFriendPageFans> userB = fbClient
						  .executeFqlQuery(
								"SELECT uid,page_id,type,profile_section,created_time FROM page_fan WHERE uid = "+usr3.getUid(),
								FqlFriendPageFans.class);
				  if(userA.size() == 0||userB.size() == 0)//I did not control the usr is usr3 so even if so it returns zero if she has no likes.
				  {
					  similarityRatio = 0;
				  }else{
					  if(usr.equals(usr3))
					  {
						  similarityRatio = 1.0;
					  }else{
						  for(FqlFriendPageFans userA_PageLike:userA)
						  {
							  for(FqlFriendPageFans userB_PageLike:userB)
							  {
								  if(userA_PageLike.getPage_id().equals(userB_PageLike.getPage_id()))
								  {
									  similarPageCount++;
								  }
							  }
						  }
						  similarityRatio = (double)similarPageCount/(userA.size());
					  }
					  //((ArrayList)simMatrix.get(simMatrix.indexOf(usr))).add(new ArrayList());
					  simMatrix[usrCounter][usr3Counter] = similarityRatio;
				  //System.out.println("Writing similarity rating between "+usr.name+" and "+usr3.name+" is "+similarityRatio);
				  usr3Counter++;
				  }	  
			  }
			  usrCounter++;
		 }
		 return simMatrix;
		
	}
	@SuppressWarnings("unused")
	private static void calculateUserSimilarityMatrixWithUserRemoval(FacebookClient fbClient) {
		out.println("* FQL Query *");
		ArrayList<FqlUser> friends = new ArrayList<FqlUser>();
		double[][] simM = new double[LIMIT][LIMIT];
		try
		{
			//Get 10 friends
			 List<FqlUser> userFriends = fbClient
						.executeFqlQuery(
								"SELECT uid, name FROM user WHERE uid = me() OR uid IN (SELECT uid2 FROM friend WHERE uid1 = me()) LIMIT "+LIMIT,
								FqlUser.class);
			 //Copy all friends to ArrayList
			 for(FqlUser copyUser:userFriends)
			 {
				 friends.add(copyUser);
			 }
			//Get all friends for size
			 List<FqlUser> allFriends= fbClient
						.executeFqlQuery(
								"SELECT uid, name FROM user WHERE uid = me() OR uid IN (SELECT uid2 FROM friend WHERE uid1 = me())",
								FqlUser.class);
				 
			 friends = (ArrayList<FqlUser>) checkZeroLikes(fbClient,friends);
			 int missingFriends = LIMIT - friends.size();
			 int newLimit = LIMIT;
			 int hashOverSizeCounter = 1; //This variable is to automate the oversize fitting. If it goes negative, it still works as a positive effect
			 for(int i = 0; i < missingFriends;i++)
			 {
				 //Prepare limit
				 newLimit = (int) (newLimit*2);//Hash function for new people
				 if(newLimit >= allFriends.size())
				 {
					 newLimit = LIMIT - hashOverSizeCounter++;
				 }
				 FqlUser newFriend = null;
				 List <FqlUser> newFriends =  fbClient
							.executeFqlQuery(
									"SELECT uid, name FROM user WHERE uid IN (SELECT uid2 FROM friend WHERE uid1 = me()) LIMIT "+newLimit,
									FqlUser.class);
				 newFriend = newFriends.get(newLimit-1);
				 if(!friends.contains(newFriend)&&checkZeroLikes(newFriend,fbClient)) 
					 friends.add(newFriend);
				 else
					 i--;// Eğer listede varsa bir kere daha arasın		 
			  }
			  System.out.println("Start of Writing Similarity File without Neighbourhood Removal");
			  // Create file 
			  FileWriter fstream = new FileWriter("userSimilarityWithoutNeighbourhood.txt");
			  BufferedWriter out = new BufferedWriter(fstream);	
			  simM = calculateSimMatrix(fbClient, friends);
			  //Print similarity Matrix
			  for(int x = 0; x < LIMIT;x++)
			  {	 
				 for(int j = 0; j < LIMIT;j++)
				 {
					 out.write(String.valueOf(simM[x][j]));
					 if(j != LIMIT -1)
						 out.write(",");
				 }
				 out.write("\n");
			  }
			  //Close the output stream
			  out.close();
			  System.out.println("End of Writing File");
			  friends = clearZeroNeighbours(fbClient, friends,simM);
			  //Remove the missing parts
			  Iterator<FqlUser> iter = friends.iterator();
			  while(iter.hasNext())
			  {
				  FqlUser usr = iter.next();
				  if(usr.getUid().equals("Delete"))
				  {
					  iter.remove();
				  }
			  }
			  //Check the zero like people
			  int counter = 0;
			  while(counter < friends.size())
			  {
				  counter = 0;
				  missingFriends = LIMIT - friends.size();
				  newLimit = LIMIT;
				  hashOverSizeCounter = 1; //This variable is to automate the oversize fitting. If it goes negative, it still works as a positive effect
				  for(int i = 0; i < missingFriends;i++)
				  {
					 //Prepare limit
					 newLimit = (int) (newLimit*2);//Hash function for new people
					 if(newLimit >= allFriends.size())
					 {
						 newLimit = LIMIT - hashOverSizeCounter++;
					 }
					 FqlUser newFriend = null;
					 List <FqlUser> newFriends =  fbClient
								.executeFqlQuery(
										"SELECT uid, name FROM user WHERE uid IN (SELECT uid2 FROM friend WHERE uid1 = me()) LIMIT "+newLimit,
										FqlUser.class);
					 newFriend = newFriends.get(newLimit-1);
					 if(!friends.contains(newFriend)&&checkZeroLikes(newFriend,fbClient)) 
						 friends.add(newFriend);
					 else
						 i--;// Eğer listede varsa bir kere daha arasın		 
				  }
				  simM = calculateSimMatrix(fbClient, friends);//Recalculate the changed parts again
				  friends = clearZeroNeighbours(fbClient, friends,simM);//Clear if added parts have no connection
				  
				  //Remove the missing parts
				  Iterator<FqlUser> iter2 = friends.iterator();
				  while(iter2.hasNext())
				  {
					  FqlUser usr = iter2.next();
					  if(usr.getUid().equals("Delete"))
					  {
						  iter2.remove();
					  }else{
						  counter++;
					  }
				  }
			  }
			  System.out.println("Start of Writing Similarity File with Neighbourhood Removal");
			  // Create file 
			  FileWriter fstream2 = new FileWriter("userSimilarityWithNeighbourhood.txt");
			  BufferedWriter out2 = new BufferedWriter(fstream2);
			 //Print similarity Matrix
			 for(int x = 0; x < LIMIT;x++)
			 {	 
				 for(int j = 0; j < LIMIT;j++)
				 {
					 out2.write(String.valueOf(simM[x][j]));
					 if(j != LIMIT-1)
						 out2.write(",");
				 }
				 out2.write("\n");
			 }
			 
			 //Close the output stream
			  out2.close();
			  System.out.println("End of Writing File");
			
		}catch (Exception e)
		{
			//Catch exception if any
				  System.err.println("Error: " + e.getMessage());
		}
	}
	@SuppressWarnings("unused")
	private static void calculateUserSimilarityMatrixWithUserRemovalNeighbour(FacebookClient fbClient) {
		out.println("* FQL Query *");
		ArrayList<FqlUser> friends = new ArrayList<FqlUser>();
		double[][] simM = new double[LIMIT][LIMIT];
		try
		{
			//Get all friends for size
			 List<FqlUser> allFriends= fbClient
						.executeFqlQuery(
								"SELECT uid, name FROM user WHERE uid = me() OR uid IN (SELECT uid2 FROM friend WHERE uid1 = me())",
								FqlUser.class);
				 
			 friends = (ArrayList<FqlUser>) checkZeroLikes(fbClient,friends);
			 int missingFriends = LIMIT - friends.size();
			 int newLimit = LIMIT;
			 int hashOverSizeCounter = 1; //This variable is to automate the oversize fitting. If it goes negative, it still works as a positive effect
			 for(int i = 0; i < missingFriends;i++)
			 {
				 //Prepare limit
				 newLimit = (int) (newLimit*2);//Hash function for new people
				 if(newLimit >= allFriends.size())
				 {
					 newLimit = LIMIT - hashOverSizeCounter++;
				 }
				 FqlUser newFriend = null;
				 List <FqlUser> newFriends =  fbClient
							.executeFqlQuery(
									"SELECT uid, name FROM user WHERE uid IN (SELECT uid2 FROM friend WHERE uid1 = me()) LIMIT "+newLimit,
									FqlUser.class);
				 newFriend = newFriends.get(newLimit-1);
				 if(!friends.contains(newFriend)&&checkZeroLikes(newFriend,fbClient)) 
					 friends.add(newFriend);
				 else
					 i--;// Eğer listede varsa bir kere daha arasın		 
			  }
			  System.out.println("Start of Writing Music File");
			  // Create file 
			  FileWriter fstream = new FileWriter("userSimilarity.txt");
			  BufferedWriter out = new BufferedWriter(fstream);	
			  simM = calculateSimMatrix(fbClient, friends);
			  friends = clearZeroNeighbours(fbClient, friends,simM);//Bu işlem düzgün bir değer çıkana kadar devam etmeli
			  ArrayList<FqlUser> friends2 = new ArrayList<FqlUser>();
			  for(FqlUser friend:friends)
			  {
				  if((friend.getUid()=="Delete"))
				  {
					  friends2.add(friend);
				  }
			  }
			  //Check the zero like people
			  int counter = 0;
			  while(counter < friends.size())
			  {
				  missingFriends = LIMIT - friends.size();
				  newLimit = LIMIT;
				  hashOverSizeCounter = 1; //This variable is to automate the oversize fitting. If it goes negative, it still works as a positive effect
				  for(int i = 0; i < missingFriends;i++)
				  {
					 //Prepare limit
					 newLimit = (int) (newLimit*2);//Hash function for new people
					 if(newLimit >= allFriends.size())
					 {
						 newLimit = LIMIT - hashOverSizeCounter++;
					 }
					 FqlUser newFriend = null;
					 List <FqlUser> newFriends =  fbClient
								.executeFqlQuery(
										"SELECT uid, name FROM user WHERE uid IN (SELECT uid2 FROM friend WHERE uid1 = me()) LIMIT "+newLimit,
										FqlUser.class);
					 newFriend = newFriends.get(newLimit-1);
					 if(!friends.contains(newFriend)&&checkZeroLikes(newFriend,fbClient)) 
						 friends.add(newFriend);
					 else
						 i--;// Eğer listede varsa bir kere daha arasın		 
				  }
				  simM = reCalculateSimMatrix(fbClient, friends, simM);//Recalculate the changed parts again
				  friends = clearZeroNeighbours(fbClient, friends,simM);//Clear if added parts have no connection
				  ArrayList<FqlUser> friends3 = new ArrayList<FqlUser>();
				  for(FqlUser friend:friends)
				  {
					  if(!(friend.getUid()=="Delete"))
					  {
						  counter ++;
					  }else{
						  friends3.add(friend);
					  }
				  }
			  }
			  //Print similarity Matrix
			 for(int x = 0; x < LIMIT;x++)
			 {	 
				 for(int j = 0; j < LIMIT;j++)
				 {
					 out.write(String.valueOf(simM[x][j]));
					 if(j != LIMIT-1)
						 out.write(",");
				 }
				 out.write("\n");
			 }
			 
			 //Close the output stream
			  out.close();
			  System.out.println("End of Writing File");
			
		}catch (Exception e)
		{//Catch exception if any
				  System.err.println("Error: " + e.getMessage());
		}
	}
	private static ArrayList<FqlUser> clearZeroNeighbours(
			FacebookClient fbClient, ArrayList<FqlUser> friends, double[][] simM) {
		for(int i = 0; i < LIMIT;i++)
		{
			Boolean remove = true;
			for(int j = 0; j < LIMIT; j++)
			{
				if((simM[i][j]!= 0||simM[j][i] != 0) && (i != j))//Bu kontrolde bir problem var.
				{
					remove = false;
					break;
				}
			}
			if(remove)
				friends.get(i).setUid("Delete");//We must only mark them here because it can cause wrong friends removal from the set
		}
		return friends;
	}
	private static boolean checkZeroLikes(FqlUser newFriend,FacebookClient fbClient) {
		List<FqlFriendPageFans> userA = fbClient
				  .executeFqlQuery(
						"SELECT uid,page_id,type,profile_section FROM page_fan WHERE uid = "+newFriend.getUid(),
						FqlFriendPageFans.class);
		  if(userA.size() == 0)
		  {
			  return false;
		  }  
		  return true;
	}
	private static ArrayList<FqlUser> checkZeroLikes(FacebookClient fbClient,
			ArrayList<FqlUser> friends) {
		 for(Iterator<FqlUser> it = friends.iterator(); it.hasNext();)
		 { 
			 FqlUser usr = it.next();
			  List<FqlFriendPageFans> userA = fbClient
					  .executeFqlQuery(
							"SELECT uid,page_id,type,profile_section FROM page_fan WHERE uid = "+usr.getUid(),
							FqlFriendPageFans.class);
			  if(userA.size() == 0)
			  {
				  it.remove();
			  }
		 }
		 return friends;
	}
	@SuppressWarnings("unused")
	private static void calculateUserSimilarityMatrix10(FacebookClient fbClient) {
		out.println("* FQL Query *");
		try
		{
			//Get 10 friends
			 List<FqlUser> friends = fbClient
						.executeFqlQuery(
								"SELECT uid, name FROM user WHERE uid = me() OR uid IN (SELECT uid2 FROM friend WHERE uid1 = me()) LIMIT 20",
								FqlUser.class);
			 System.out.println("Start of Writing Music File");
			  // Create file 
			  FileWriter fstream = new FileWriter("userMusicSimilarity.txt");
			  BufferedWriter out = new BufferedWriter(fstream);
			  //Writing header as friends' names 
			  for(FqlUser usr2:friends)
			  {
				  out.write(usr2.getName()+",");
			  }
			  out.write("\n");
			  //For each user
			 for(FqlUser usr:friends)
			 {
				  //Add user name to header
				  out.write(usr.getName()+",");
				  //Get the user's page likes
				  List<FqlFriendPageFans> userA = fbClient
						  .executeFqlQuery(
								"SELECT uid,page_id,type,profile_section FROM page_fan WHERE uid = "+usr.getUid(),
								FqlFriendPageFans.class);
				  for(FqlUser usr3:friends)
				  {
					  int similarPageCount = 0;
					  //Get the next person's page likes
					  List<FqlFriendPageFans> userB = fbClient
							  .executeFqlQuery(
									"SELECT uid,page_id,type,profile_section,created_time FROM page_fan WHERE uid = "+usr3.getUid(),
									FqlFriendPageFans.class);
					  if(userA.size() == 0||userB.size() == 0)
					  {
						  similarPageCount = 0;
						  out.write(similarPageCount+",");
					  }else{
						  for(FqlFriendPageFans userA_PageLike:userA)
						  {
							  for(FqlFriendPageFans userB_PageLike:userB)
							  {
								  if(userA_PageLike.getPage_id().equals(userB_PageLike.getPage_id()))
								  {
									  similarPageCount++;
								  }
							  }
						  }
						  double similarityRatio = (double)similarPageCount/(userA.size());
					  out.write(similarityRatio+",");
					  System.out.println("Writing similarity rating between "+usr.getName()+" and "+usr3.getName()+" is "+similarityRatio);
					  }	  
				  }
				  out.write("\n");
			 }
			 //Close the output stream
			  out.close();
			  System.out.println("End of Writing File");
			
		}catch (Exception e)
		{//Catch exception if any
				  System.err.println("Error: " + e.getMessage());
		}
	}
	//Query all likes of 10 people in ME profile from like table
	@SuppressWarnings("unused")
	private static void calculateUserSimilarityMatrix10Like(FacebookClient fbClient) {
		out.println("* FQL Query *");
		try
		{
			//Get 10 friends
			 List<FqlUser> friends = fbClient
						.executeFqlQuery(
								"SELECT uid, name FROM user WHERE uid = me() OR uid IN (SELECT uid2 FROM friend WHERE uid1 = me()) LIMIT 100",
								FqlUser.class);
			 System.out.println("Start of Writing Music File");
			  // Create file 
			  FileWriter fstream = new FileWriter("userMusicSimilarityLike.txt");
			  BufferedWriter out = new BufferedWriter(fstream);
			  //Writing header as friends' names 
			  for(FqlUser usr2:friends)
			  {
				  out.write(usr2.getName()+",");
			  }
			  out.write("\n");
			  //For each user
			 for(FqlUser usr:friends)
			 {
				  //Add user name to header
				  out.write(usr.getName()+",");
				  //Get the user's page likes
				  List<FqlLike> userA = fbClient
						  .executeFqlQuery(
								"SELECT user_id,post_id,object_type,object_id FROM like WHERE user_id = "+usr.getUid(),
								FqlLike.class);
				  for(FqlUser usr3:friends)
				  {
					  int similarPageCount = 0;
					  //Get the next person's page likes
					  List<FqlLike> userB = fbClient
							  .executeFqlQuery(
									"SELECT user_id,post_id,object_type,object_id  FROM like WHERE user_id = "+usr3.getUid(),
									FqlLike.class);
					  if(userA.size() == 0||userB.size() == 0)
					  {
						  similarPageCount = 0;
						  out.write(similarPageCount+",");
					  }else{
						  for(FqlLike userA_PageLike:userA)
						  {
							  for(FqlLike userB_PageLike:userB)
							  {
								  if(userA_PageLike.object_id == userB_PageLike.object_id)
								  {
									  similarPageCount++;
								  }
							  }
						  }
						  double similarityRatio = (double)similarPageCount/(userA.size()+userB.size());
					  out.write(similarityRatio+",");  
					  }	  
				  }
				  out.write("\n");
			 }
			 //Close the output stream
			  out.close();
			  System.out.println("End of Writing File");
			
		}catch (Exception e)
		{//Catch exception if any
				  System.err.println("Error: " + e.getMessage());
		}
	}
	//Query all likes of 10 people in ME profile from like table
	@SuppressWarnings("unused")
	private static void calculateUserSimilarityMatrixPool(FacebookClient fbClient) {
		out.println("* FQL Query *");
		try
		{
			System.out.println("Start of Writing Music File");
			// Create file 
			FileWriter fstream = new FileWriter("userMusicSimilarityPool.txt");
			BufferedWriter out = new BufferedWriter(fstream);
			//Writing header as TYPES 
			out.write("PAGE_ID\tTYPE\n");
			//Get the user's page 
			List<FqlFriendLikedPages> users = fbClient
					.executeFqlQuery(
							"SELECT uid,page_id,type,profile_section,created_time FROM page_fan WHERE uid IN (SELECT uid2 FROM friend WHERE uid1 = me() LIMIT 10)",
							FqlFriendLikedPages.class); 
			out.write(users.toString());
			//Close the output stream
			out.close();
			System.out.println("End of Writing File");

		}catch (Exception e)
		{	//Catch exception if any
			System.err.println("Error: " + e.getMessage());
		}
	}
	public static Comparator<FqlFriendLikedPages> LikeComparator = new Comparator<FqlFriendLikedPages>() {
		@Override
			  public int compare(FqlFriendLikedPages o1, FqlFriendLikedPages o2)
			  {
				  return (o1.frequency < o2.frequency ? 1 : (o1.frequency > o2.frequency ? -1:0));
			  }

		@Override
		public Comparator<FqlFriendLikedPages> reversed() {
			// TODO Auto-generated method stub
			return null;
		}

		@Override
		public Comparator<FqlFriendLikedPages> thenComparing(
				Comparator<? super FqlFriendLikedPages> other) {
			// TODO Auto-generated method stub
			return null;
		}

		@Override
		public <U> Comparator<FqlFriendLikedPages> thenComparing(
				Function<? super FqlFriendLikedPages, ? extends U> keyExtractor,
				Comparator<? super U> keyComparator) {
			// TODO Auto-generated method stub
			return null;
		}

		@Override
		public <U extends Comparable<? super U>> Comparator<FqlFriendLikedPages> thenComparing(
				Function<? super FqlFriendLikedPages, ? extends U> keyExtractor) {
			// TODO Auto-generated method stub
			return null;
		}

		@Override
		public Comparator<FqlFriendLikedPages> thenComparingInt(
				ToIntFunction<? super FqlFriendLikedPages> keyExtractor) {
			// TODO Auto-generated method stub
			return null;
		}

		@Override
		public Comparator<FqlFriendLikedPages> thenComparingLong(
				ToLongFunction<? super FqlFriendLikedPages> keyExtractor) {
			// TODO Auto-generated method stub
			return null;
		}

		@Override
		public Comparator<FqlFriendLikedPages> thenComparingDouble(
				ToDoubleFunction<? super FqlFriendLikedPages> keyExtractor) {
			// TODO Auto-generated method stub
			return null;
		}

		};
	//Query all likes of 10 people in ME profile from like table
	@SuppressWarnings("unused")
	private static void calculateUserLikePool(FacebookClient fbClient) {
		List<FqlFriendLikedPages> likesPool = new ArrayList<FqlFriendLikedPages>();
		out.println("* FQL Query *");
		try
		{
			//Get 10 friends
			 List<FqlUser> friends = fbClient
						.executeFqlQuery(
								"SELECT uid, name FROM user WHERE uid = me() OR uid IN (SELECT uid2 FROM friend WHERE uid1 = me()) LIMIT 50",
								FqlUser.class);
			System.out.println("Start of Writing Likes File");
			// Create file 
			FileWriter fstream = new FileWriter("userFriendsPageLikePool.txt");
			BufferedWriter out = new BufferedWriter(fstream);
			//Writing header as TYPES 
			out.write("PAGE_ID\tTYPE\tCOUNT\n");
			//Get the user's page 
			for(FqlUser usr:friends)
			 {
				  //Get the user's page likes
				  List<FqlFriendLikedPages> userA = fbClient
						  .executeFqlQuery(
								"SELECT uid,page_id,type,profile_section,created_time FROM page_fan WHERE uid = "+usr.getUid(),
								FqlFriendLikedPages.class);
				  for(FqlFriendLikedPages userAlike:userA)
				  {
					  /* USING ITERATOR IS NOT WORKING
					  if(!likesPool.contains(userAlike))
					  {
						  userAlike.frequency++;
						  likesPool.add(userAlike);
					  }else{
						  Iterator<FqlFriendLikedPages> iter = likesPool.iterator();
						  while(iter.hasNext())
						  {
							  FqlFriendLikedPages friend = iter.next();
							  if(friend.equals(userAlike))
							  {
								  friend.frequency++;
								  likesPool.remove(userAlike);
								  likesPool.add(friend);
							  }
						  }
						  
					  }*/
					  int exist = 0;
					  Iterator<FqlFriendLikedPages> iter = likesPool.iterator();
					  while(iter.hasNext())
					  {
						  FqlFriendLikedPages nextLike = iter.next();
						  if(nextLike.page_id.equals(userAlike.page_id))
						  {
							  userAlike.frequency = nextLike.frequency + 1;
							  likesPool.remove(nextLike);
							  likesPool.add(userAlike);
							  exist = 1;
							  break;
						  }
					  }
					  if(exist == 0)
					  {
						  userAlike.frequency++;
						  likesPool.add(userAlike);
					  }
				  }
			 }
			Collections.sort(likesPool, LikeComparator);
			//Write to file
			out.write(likesPool.toString());
			//Close the output stream
			out.close();
			System.out.println("End of Writing File");

		}catch (Exception e)
		{	//Catch exception if any
			System.err.println("Error: " + e.getMessage());
		}
	}
	//Query all likes of 10 people in ME profile from like table
	private static void calculateUserLikePoolWithUserRemoval(FacebookClient fbClient) {
		List<FqlFriendLikedPages> likesPool = new ArrayList<FqlFriendLikedPages>();
		out.println("* FQL Query *");
		try
		{
			//Get 10 friends
			 List<FqlUser> friends = fbClient
						.executeFqlQuery(
								"SELECT uid, name FROM user WHERE uid = me() OR uid IN (SELECT uid2 FROM friend WHERE uid1 = me()) LIMIT 50",
								FqlUser.class);
			System.out.println("Start of Writing Likes File");
			// Create file 
			FileWriter fstream = new FileWriter("userFriendsPageLikePool.txt");
			BufferedWriter out = new BufferedWriter(fstream);
			//Writing header as TYPES 
			out.write("PAGE_ID\tTYPE\tCOUNT\n");
			//Get the user's page 
			for(FqlUser usr:friends)
			 {
				  //Get the user's page likes
				  List<FqlFriendLikedPages> userA = fbClient
						  .executeFqlQuery(
								"SELECT uid,page_id,type,profile_section FROM page_fan WHERE uid = "+usr.getUid(),
								FqlFriendLikedPages.class);
				  for(FqlFriendLikedPages userAlike:userA)
				  {
					  int exist = 0;
					  Iterator<FqlFriendLikedPages> iter = likesPool.iterator();
					  while(iter.hasNext())
					  {
						  FqlFriendLikedPages nextLike = iter.next();
						  if(nextLike.page_id.equals(userAlike.page_id))
						  {
							  userAlike.frequency = nextLike.frequency + 1;
							  likesPool.remove(nextLike);
							  likesPool.add(userAlike);
							  exist = 1;//If user was in the list
							  break;
						  }
					  }
					  if(exist == 0) // If user has added to the list first time
					  {
						  userAlike.frequency++;
						  likesPool.add(userAlike);
					  }
				  }
			 }
			Collections.sort(likesPool, LikeComparator);
			//Write to file
			out.write(likesPool.toString());
			//Close the output stream
			out.close();
			System.out.println("End of Writing File");

		}catch (Exception e)
		{	//Catch exception if any
			System.err.println("Error: " + e.getMessage());
			System.err.println("ErrorString: " + e.toString());
		}
	}
	
	@SuppressWarnings("unused")
	private static void getFriendsMusic(FacebookClient fbClient) {
		out.println("* FQL Query *");
		try
		{
			  System.out.println("Start of Writing File");
			  // Create file 
			  FileWriter fstream = new FileWriter("friendMusic.txt");
			  BufferedWriter out = new BufferedWriter(fstream);
			  List<FqlFriendMusic> users = fbClient
						.executeFqlQuery(
								"SELECT uid, name, pic_square,music FROM user WHERE uid = me() OR uid IN (SELECT uid2 FROM friend WHERE uid1 = me()) order by name",
								FqlFriendMusic.class);
			  out.write(users.toString());
			  //Close the output stream
			  out.close();
			  System.out.println("End of Writing File");
		}catch (Exception e)
		{//Catch exception if any
				  System.err.println("Error: " + e.getMessage());
		}
		
	}
	@SuppressWarnings("unused")
	private static void getFriendsMovies(FacebookClient fbClient) {
		out.println("* FQL Query *");
		try
		{
			  System.out.println("Start of Writing File");
			  // Create file 
			  FileWriter fstream = new FileWriter("friendMovies.txt");
			  BufferedWriter out = new BufferedWriter(fstream);
			  List<FqlFriendMovies> users = fbClient
						.executeFqlQuery(
								"SELECT uid, name, pic_square,movies FROM user WHERE uid = me() OR uid IN (SELECT uid2 FROM friend WHERE uid1 = me()) order by name",
								FqlFriendMovies.class);
			  out.write(users.toString());
			  //Close the output stream
			  out.close();
			  System.out.println("End of Writing File");
		}catch (Exception e)
		{//Catch exception if any
				  System.err.println("Error: " + e.getMessage());
		}
		
	}
	@SuppressWarnings("unused")
	private static void getFriendsBooks(FacebookClient fbClient) {
		out.println("* FQL Query *");
		try
		{
			  System.out.println("Start of Writing File");
			  // Create file 
			  FileWriter fstream = new FileWriter("friendBooks.txt");
			  BufferedWriter out = new BufferedWriter(fstream);
			  List<FqlFriendBooks> users = fbClient
						.executeFqlQuery(
								"SELECT uid, name, pic_square,books FROM user WHERE uid = me() OR uid IN (SELECT uid2 FROM friend WHERE uid1 = me()) order by name",
								FqlFriendBooks.class);
			  out.write(users.toString());
			  //Close the output stream
			  out.close();
			  System.out.println("End of Writing File");
		}catch (Exception e)
		{//Catch exception if any
				  System.err.println("Error: " + e.getMessage());
		}
		
	}
	@SuppressWarnings("unused")
	private static void listLikes(FacebookClient fbClient) {
		Connection<User> friendList = fbClient.fetchConnection("me/friends",User.class);
		List<User> connections = friendList.getData();
		for(User cns: connections){
			User friend = fbClient.fetchObject(cns.getId(), User.class);
			out.print(cns.getId()+"-");
			out.print(cns.getName()+"-");
			//out.print(friend.getRelationshipStatus());
			for(String interest:friend.getInterestedIn())
			{
				out.print(interest+"-");
			}
			out.println();
		}
	}

	@SuppressWarnings("unused")
	private static void fetchMyFriends(FacebookClient fbClient) {
		User user = fbClient.fetchObject("me", User.class);
		// User userT = fbClient.fetchObject("", User.class);

		out.println("User name: " + user.getName());
		out.println("* Fetching connections *");

		Connection<User> myFriends = fbClient.fetchConnection("me/friends",
				User.class);

		out.println("Count of my friends: " + myFriends.getData().size());
		// out.println("Count of my friends: " +
		// myFriends.getData().contains(userT));
	}


	@SuppressWarnings("unused")
	private static void searchFriend(FacebookClient fbClient, String friendName) {
		out.println("* Searching connections *");
		Connection<User> targetedSearch = fbClient.fetchConnection("me/friends",
				User.class, Parameter.with("q", friendName),
				Parameter.with("type", "user"));

		List<User> connectionsSearch = targetedSearch.getData();
		for(User cns: connectionsSearch){
			out.print(cns.getId()+"-");
			out.println(cns.getName());
		}
	}

	@SuppressWarnings("unused")
	private static void listFriendLists(FacebookClient fbClient) {
		out.println("* Call that returns a list *");

		Connection<User> friendlists = fbClient.fetchConnection("me/friendlists",User.class);
		List<User> connections = friendlists.getData();
		for(User cns: connections){
			out.print(cns.getId()+"-");
			out.println(cns.getName());
		}
	}

	static void queryAllLikes(FacebookClient fbClient) {
		out.println("* FQL Query *");
		try
		{
			  System.out.println("Start of Writing File");
			  // Create file 
			  FileWriter fstream = new FileWriter("friendLikes.txt");
			  BufferedWriter out = new BufferedWriter(fstream);
			  List<FqlFriendLikedPages> users = fbClient
						.executeFqlQuery(
								"SELECT uid, page_id,type,profile_section from page_fan where uid IN(SELECT uid2 from friend where uid1=me())",
								FqlFriendLikedPages.class);
			  Connection<User> myFriends = fbClient.fetchConnection("me/friends",User.class);
			  List<User> connections = myFriends.getData();
				for(User cns: connections){
					List<FqlFriendLikes> likes = fbClient
							.executeFqlQuery(
									"SELECT object_id,object_type FROM like WHERE user_id ="+cns.getId(),
									FqlFriendLikes.class);
					for(FqlFriendLikes like:likes)
					{
						out.write(like.toString()+","+cns.getId()+"\n");
					}
				}
			  
			  
			  out.write(users.toString());
			  //Close the output stream
			  out.close();
			  System.out.println("End of Writing File");
		}catch (Exception e)
		{//Catch exception if any
				  System.err.println("Error: " + e.getMessage());
		}
			  
	}
	
	static void queryAllURLLikes(FacebookClient fbClient) {
		out.println("* FQL Query *");
		try
		{
			  System.out.println("Start of Writing File");
			  // Create file 
			  FileWriter fstream = new FileWriter("friendURLLikes.txt");
			  BufferedWriter out = new BufferedWriter(fstream);
			  Connection<User> myFriends = fbClient.fetchConnection("me/friends",User.class);
			  List<User> connections = myFriends.getData();
				for(User cns: connections){
					List<FqlFriendURLLikes> likes = fbClient
							.executeFqlQuery(
									"SELECT url FROM url_like WHERE user_id ="+cns.getId(),
									FqlFriendURLLikes.class);
					for(FqlFriendURLLikes like:likes)
					{
						out.write(like.toString()+","+cns.getId()+"\n");
					}
				}
			  //Close the output stream
			  out.close();
			  System.out.println("End of Writing File");
		}catch (Exception e)
		{//Catch exception if any
				  System.err.println("Error: " + e.getMessage());
		}
			  
	}
	static void fetchConnections(FacebookClient fbClient) {
		out.println("* Fetching connections *");

		Connection<User> myFriends = fbClient.fetchConnection("me/friends",
				User.class);
		Connection<Post> myFeed = fbClient.fetchConnection("me/feed",
				Post.class);

		out.println("Count of my friends: " + myFriends.getData().size());

		if (myFeed.getData().size() > 0)
			out.println("Feed size: " + myFeed.getData().size());
		List<Post> data = myFeed.getData();
		for (Post post : data) {
			out.println("First item in my feed: " + post.getMessage() + "\t"
					+ post.getCaption() + "\t");
		}
		/*
		 * while (myFeed.iterator().hasNext()) { Post myFeedPost = (Post)
		 * myFeed.iterator().next(); out.println("First item in my feed: " +
		 * myFeed.getData().get(0).getMessage()); }
		 */
		// out.println("First item in my feed: " +
		// myFeed.getData().get(0).getMessage());
	}
}  

