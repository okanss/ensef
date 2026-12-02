/*
 * Copyright (c) 2010-2012 Mark Allen.
 * 
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 * 
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 * 
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */

package com.facebook;

import static java.lang.String.format;
import static java.lang.System.currentTimeMillis;
import static java.lang.System.out;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.restfb.Connection;
import com.restfb.DefaultFacebookClient;
import com.restfb.DefaultJsonMapper;
import com.restfb.Facebook;
import com.restfb.FacebookClient;
import com.restfb.JsonMapper;
import com.restfb.Parameter;
import com.restfb.json.JsonArray;
import com.restfb.json.JsonObject;
import com.restfb.types.Page;
import com.restfb.types.Post;
import com.restfb.types.Url;
import com.restfb.types.User;
import com.restfb.types.User.Education;
import com.restfb.types.User.Work;

/**
 * Examples of RestFB's Graph API functionality.
 * 
 * @author <a href="http://restfb.com">Mark Allen</a>
 */
@SuppressWarnings("deprecation")
public class GraphReader{
  /**
   * RestFB Graph API client.
   */
  private final FacebookClient facebookClient;

  /**
   * Entry point. You must provide a single argument on the command line: a
   * valid Graph API access token.
   * 
   * @param args
   *          Command-line arguments.
   * @throws IllegalArgumentException
   *           If no command-line arguments are provided.
   */
  public static void main(String[] args) {
   /* if (args.length == 0)
   
      throw new IllegalArgumentException("You must provide an OAuth access token parameter. "
          + "See README for more information.");*/

    new GraphReader("REDACTED").runEverything();
  }

  GraphReader(String accessToken) 
  {
    facebookClient = new DefaultFacebookClient(accessToken);
  }

  void runEverything() {
    fetchObject();
    fetchObjects();
    fetchObjectsAsJsonObject();
    fetchConnections();
    fetchDifferentDataTypesAsJsonObject();
    query();
    multiquery();
    search();
    metadata();
    paging();
    selection();
    parameters();
    rawJsonResponse();
  }

  void fetchObject() {
    out.println("* Fetching single objects *");

    User user = facebookClient.fetchObject("me", User.class);
    Page page = facebookClient.fetchObject("cocacola", Page.class);

    out.println("User name: " + user.getName());
    out.println("Page likes: " + page.getLikes());
  }

  void fetchObjectsAsJsonObject() {
    out.println("* Fetching multiple objects at once as a JsonObject *");

    List<String> ids = new ArrayList<String>();
    ids.add("btaylor");
    ids.add("http://www.imdb.com/title/tt0117500/");

    // Make the API call
    JsonObject results = facebookClient.fetchObjects(ids, JsonObject.class);

    // Pull out JSON data by key and map each type by hand.
    JsonMapper jsonMapper = new DefaultJsonMapper();
    User user = jsonMapper.toJavaObject(results.getString("btaylor"), User.class);
    Url url = jsonMapper.toJavaObject(results.getString("http://www.imdb.com/title/tt0117500/"), Url.class);

    out.println("User is " + user);
    out.println("URL is " + url);
  }

  void fetchObjects() {
    out.println("* Fetching multiple objects at once *");

    FetchObjectsResults fetchObjectsResults =
        facebookClient.fetchObjects(Arrays.asList("me", "cocacola"), FetchObjectsResults.class);

    out.println("User name: " + fetchObjectsResults.me.getName());
    out.println("Page likes: " + fetchObjectsResults.page.getLikes());
  }

  void fetchDifferentDataTypesAsJsonObject() {
    out.println("* Fetching different types of data as JsonObject *");

    JsonObject btaylor = facebookClient.fetchObject("btaylor", JsonObject.class);
    out.println(btaylor.getString("name"));

    JsonObject photosConnection = facebookClient.fetchObject("me/photos", JsonObject.class);
    JsonArray photosConnectionData = photosConnection.getJsonArray("data");

    if (photosConnectionData.length() > 0) {
      String firstPhotoUrl = photosConnectionData.getJsonObject(0).getString("source");
      out.println(firstPhotoUrl);
    }

    String query = "SELECT uid, name FROM user WHERE uid=220439 or uid=7901103";
    List<JsonObject> queryResults = facebookClient.executeFqlQuery(query, JsonObject.class);

    if (queryResults.size() > 0)
      out.println(queryResults.get(0).getString("name"));
  }

  /**
   * Holds results from a "fetchObjects" call.
   */
  public static class FetchObjectsResults {
    @Facebook
    User me;

    @Facebook(value = "cocacola")
    Page page;
  }

  void fetchConnections() {
    out.println("* Fetching connections *");

    Connection<User> myFriends = facebookClient.fetchConnection("me/friends", User.class);
    Connection<Post> myFeed = facebookClient.fetchConnection("me/feed", Post.class);

    out.println("Count of my friends: " + myFriends.getData().size());

    if (myFeed.getData().size() > 0)
      out.println("First item in my feed: " + myFeed.getData().get(0).getMessage());
  }

  void query() {
    out.println("* FQL Query *");

    List<FqlUser> users =
        facebookClient.executeFqlQuery("SELECT uid, name FROM user WHERE uid=220439 or uid=7901103", FqlUser.class);

    out.println("User: " + users);
  }

  void multiquery() {
    out.println("* FQL Multiquery *");

    Map<String, String> queries = new HashMap<String, String>();
    queries.put("users", "SELECT uid, name FROM user WHERE uid=220439 OR uid=7901103");
    queries.put("likers", "SELECT user_id FROM like WHERE object_id=0 /*REDACTED_ID*/");

    MultiqueryResults multiqueryResults = facebookClient.executeFqlMultiquery(queries, MultiqueryResults.class);

    out.println("Users: " + multiqueryResults.users);
    out.println("People who liked: " + multiqueryResults.likers);
  }

  /**
   * Holds results from an "executeQuery" call.
   * <p>
   * Be aware that FQL fields don't always map to Graph API Object fields.
   */
  public static class FqlUser {
    @Facebook
	private
    String uid;

    @Facebook
	private
    String name;
    
    @Facebook
	private
    String interests;
    
    @Facebook
	private
    String movies;
    
    @Facebook
	private
    String music;
    
    @Facebook
	private
    String profile_url;
    
    @Facebook
	private
    String sports;
    
    @Facebook
	private
    String tv;

	@Facebook
	private
    String birthday;
	
	@Facebook
	private
    String gender;
	
	@Facebook
	private
    List<Education> education;
	
	@Facebook
	private
    List<Work> occupation;
	
	@Facebook
	private
    String political;
	
	@Facebook
	private
    String religion;
	
	@Facebook
	private
    String about_me;
	
    @SuppressWarnings("unused")
	private List<FqlFriend> getFriendList(FacebookClient fbClient)
    {
    	List<FqlFriend> friendsTable = new ArrayList<GraphReader.FqlFriend>();
		out.println("* FQL Query for Friends Table *");
		//Get all page_fan pages
		friendsTable = fbClient.executeFqlQuery("SELECT uid1, uid2 FROM friend WHERE uid1 = "+this.getUid(),
				FqlFriend.class);
		return friendsTable;
    }

    @Override
    public String toString() {
      return format("%s (%s)", getName(), getUid());
    }

	public String getUid() {
		return uid;
	}

	public void setUid(String uid) {
		this.uid = uid;
	}
	public long getUidInt() {
		return Long.parseLong(uid);
	}

	public void setUidInt(double uid) {
		this.uid = Double.toString(uid);
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getInterests() {
		return interests;
	}

	public void setInterests(String interests) {
		this.interests = interests;
	}

	public String getMovies() {
		return movies;
	}

	public void setMovies(String movies) {
		this.movies = movies;
	}

	public String getMusic() {
		return music;
	}

	public void setMusic(String music) {
		this.music = music;
	}

	public String getProfile_url() {
		return profile_url;
	}

	public void setProfile_url(String profile_url) {
		this.profile_url = profile_url;
	}

	public String getSports() {
		return sports;
	}

	public void setSports(String sports) {
		this.sports = sports;
	}

	public String getTv() {
		return tv;
	}

	public void setTv(String tv) {
		this.tv = tv;
	}

	public String getBirthday() {
		return birthday;
	}

	public String getGender() {
		return gender;
	}

	public List<Education> getEducation() {
		return education;
	}

	public List<Work> getOccupation() {
		return occupation;
	}

	public String getPolitical() {
		return political;
	}

	public String getAbout_me() {
		return about_me;
	}
  }
  /**
   * Holds results from an "executeQuery" call.
   * <p>
   * Be aware that FQL fields don't always map to Graph API Object fields.
   */
  public static class FqlFriendLikedPages {
    @Facebook
    String uid;

    @Facebook
    String page_id;
    
    @Facebook
    String type;
    
    @Facebook
    String profile_section;
    
    @Facebook
   	String created_time;
    
    int frequency;


    @Override
    public String toString() {
      return format("%s\t%s\t%d\n", page_id,type,frequency);
    }
  }
  public static class FqlFriendPageFans{
	    @Facebook
	    String uid;

	    @Facebook
		private
	    String page_id;
	    
	    @Facebook
	    String type;
	    
	    public String getUid() {
			return uid;
		}

		public void setUid(String uid) {
			this.uid = uid;
		}

		public String getType() {
			return type;
		}

		public void setType(String type) {
			this.type = type;
		}

		public String getProfile_section() {
			return profile_section;
		}

		public void setProfile_section(String profile_section) {
			this.profile_section = profile_section;
		}

		@Facebook
	    String profile_section;
	    
	    @Facebook
		private
	    String created_time; 
	    
	    @Override
	    public String toString() {
	      return format("%s\t%s\t%d\n", getPage_id(),type);
	    }

		public String getPage_id() {
			return page_id;
		}

		public void setPage_id(String page_id) {
			this.page_id = page_id;
		}

		public String getCreated_time() {
			return created_time;
		}

		public void setCreated_time(String created_time) {
			this.created_time = created_time;
		}
	  }
  public static class FqlPage{
	    @Facebook
	    String page_id;
	    
	    public String getPage_id() {
			return page_id;
		}

		public void setPage_id(String page_id) {
			this.page_id = page_id;
		}

		public String getDescription() {
			return description;
		}

		public void setDescription(String description) {
			this.description = description;
		}

		public String getName() {
			return name;
		}

		public void setName(String name) {
			this.name = name;
		}

		public String getPage_url() {
			return page_url;
		}

		public void setPage_url(String page_url) {
			this.page_url = page_url;
		}

		@Facebook
	    String type;
	    
	    @Facebook
	    String categories;
	    
	    public String getCategories() {
			return categories;
		}

		public void setCategories(String categories) {
			this.categories = categories;
		}

		@Facebook
	    String description;
	    
	    @Facebook
	    String name;
	    
	    @Facebook 
	    String page_url;
	    
	    @Facebook 
	    String about;
	    

		public String getAbout() {
			return about;
		}

		public void setAbout(String about) {
			this.about = about;
		}

		public String getType() {
			return type;
		}

		public void setType(String type) {
			this.type = type;
		}
	  }
  public static class FqlFriend{
	  @Facebook
	  String uid1;
	  
	  @Facebook
	  String uid2;

	public String getUid1() {
		return uid1;
	}

	public void setUid1(String uid1) {
		this.uid1 = uid1;
	}

	public String getUid2() {
		return uid2;
	}

	public void setUid2(String uid2) {
		this.uid2 = uid2;
	}
  }
  public abstract class FqlFriendLikedPagesComparator implements Comparator<FqlFriendLikedPages>
  {
	  @Override
	  public int compare(FqlFriendLikedPages o1, FqlFriendLikedPages o2)
	  {
		  return (o1.frequency > o2.frequency ? 1 : (o1.frequency < o2.frequency ? 0:-1));
	  }
  }
  public static class FqlLike{
	  
	  @Facebook
	  int user_id;
	  
	  @Facebook
	  String post_id;
	  
	  @Facebook
	  String object_type;
	  
	  @Facebook
	  int object_id;
	  
  }
  public static class FqlFriendLikes {
	    @Facebook
	    String object_id;

	    @Facebook
	    String object_type;

	    @Override
	    public String toString() {
	      return format("%s,%s", object_id, object_type);
	    }
	  }
  public static class FqlFriendMusic {
	    @Facebook
	    String uid;

	    @Facebook
	    String name;
	    
	    @Facebook
	    String pic_square;
	    
	    @Facebook
	    String music;

	    @Override
	    public String toString() {
	      return format("%s,%s,%s,%s\n", uid, name,pic_square,music);
	    }
	  }
  public static class FqlFriendMovies {
	    @Facebook
	    String uid;

	    @Facebook
	    String name;
	    
	    @Facebook
	    String pic_square;
	    
	    @Facebook
	    String movies;

	    @Override
	    public String toString() {
	      return format("%s,%s,%s,%s\n", uid, name,pic_square,movies);
	    }
	  }
  public static class FqlFriendBooks {
	    @Facebook
	    String uid;

	    @Facebook
	    String name;
	    
	    @Facebook
	    String pic_square;
	    
	    @Facebook
	    String books;

	    @Override
	    public String toString() {
	      return format("%s,%s,%s,%s\n", uid, name,pic_square,books);
	    }
	  }
  public static class FqlFriendURLLikes {
    
	    @Facebook
	    String url;
	    
	    @Facebook
	    String user_id;

	    public String getUserId() {
			return user_id;
		}


		public void setUserId(String uid) {
			this.user_id = uid;
		}

		public String getUrl() {
			return url;
		}

		public void setUrl(String url) {
			this.url = url;
		}

		@Override
	    public String toString() {
	      return format("%s", url);
	    }
	  }
/**
  /**
   * Holds results from an "executeQuery" call.
   * <p>
   * Be aware that FQL fields don't always map to Graph API Object fields.
   */
  public static class FqlLiker {
    @Facebook("user_id")
    String userId;

    @Override
    public String toString() {
      return userId;
    }
  }

  /**
   * Holds results from a "multiquery" call.
   */
  public static class MultiqueryResults {
    @Facebook
    List<FqlUser> users;

    @Facebook
    List<FqlLiker> likers;
  }

  void search() {
    out.println("* Searching connections *");

    Connection<Post> publicSearch =
        facebookClient.fetchConnection("search", Post.class, Parameter.with("q", "watermelon"),
          Parameter.with("type", "post"));

    Connection<User> targetedSearch =
        facebookClient.fetchConnection("me/home", User.class, Parameter.with("q", "Mark"),
          Parameter.with("type", "user"));

    if (publicSearch.getData().size() > 0)
      out.println("Public search: " + publicSearch.getData().get(0).getMessage());

    out.println("Posts on my wall by friends named Mark: " + targetedSearch.getData().size());
  }

  void metadata() {
    out.println("* Metadata *");

    User userWithMetadata = facebookClient.fetchObject("me", User.class, Parameter.with("metadata", 1));

    out.println("User metadata: has albums? " + userWithMetadata.getMetadata().getConnections().hasAlbums());
  }

  void paging() {
    out.println("* Paging support *");

    Connection<User> myFriends = facebookClient.fetchConnection("me/friends", User.class);
    Connection<Post> myFeed = facebookClient.fetchConnection("me/feed", Post.class, Parameter.with("limit", 100));

    out.println("Count of my friends: " + myFriends.getData().size());

    if (myFeed.getData().size() > 0)
      out.println("First item in my feed: " + myFeed.getData().get(0));

    for (List<Post> myFeedConnectionPage : myFeed)
      for (Post post : myFeedConnectionPage)
        out.println("Post from my feed: " + post);
  }

  void selection() {
    out.println("* Selecting specific fields *");

    User user = facebookClient.fetchObject("me", User.class, Parameter.with("fields", "id,name"));

    out.println("User name: " + user.getName());
  }

  void parameters() {
    out.println("* Parameter support *");

    Date oneWeekAgo = new Date(currentTimeMillis() - 1000L * 60L * 60L * 24L * 7L);

    Connection<Post> filteredFeed =
        facebookClient.fetchConnection("me/feed", Post.class, Parameter.with("limit", 3),
          Parameter.with("until", "yesterday"), Parameter.with("since", oneWeekAgo));

    out.println("Filtered feed count: " + filteredFeed.getData().size());
  }

  void rawJsonResponse() {
    out.println("* Raw JSON *");
    out.println("User object JSON: " + facebookClient.fetchObject("me", String.class));
  }
}
