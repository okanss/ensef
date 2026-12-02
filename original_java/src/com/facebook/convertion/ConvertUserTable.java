package com.facebook.convertion;

import java.io.FileWriter;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URLEncoder;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Iterator;

import org.apache.commons.validator.UrlValidator;
import org.apache.http.HttpEntity;
import org.apache.http.HttpHeaders;
import org.apache.http.ParseException;
import org.apache.http.client.methods.CloseableHttpResponse;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.entity.StringEntity;
import org.apache.http.impl.client.CloseableHttpClient;
import org.apache.http.impl.client.HttpClients;
import org.apache.http.message.BasicHeader;
import org.apache.http.util.EntityUtils;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.openrdf.repository.RepositoryException;

import com.facebook.PageTypeImp;
import com.facebook.similarity.FillDatabase;
import com.facebook.Category;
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
import com.hp.hpl.jena.query.QueryExecution;
import com.hp.hpl.jena.query.QuerySolution;
import com.hp.hpl.jena.rdf.model.Literal;
import com.hp.hpl.jena.rdf.model.Property;
import com.hp.hpl.jena.rdf.model.RDFNode;
import com.hp.hpl.jena.rdf.model.Resource;
import com.hp.hpl.jena.sparql.engine.http.QueryEngineHTTP;
import com.hp.hpl.jena.vocabulary.OWL;
import com.hp.hpl.jena.vocabulary.RDF;

@SuppressWarnings("deprecation")
public class ConvertUserTable {
	private static FillDatabase db;
	public static AGModel model;
	//INFORMATION ABOUT THE ALLEGROGRAPH SERVER
	//static private final String SERVER_URL = "REDACTED";
	//static private final String SERVER_URL = "REDACTED";
	static private final String SERVER_URL = "REDACTED";
	//static private final String SERVER_URL = "REDACTED";
	static private final String CATALOG_ID = "/";
	//static private final String REPOSITORY_ID = "FBDATA";FBDATA_DBpediaSpotlight_Test
	static private final String REPOSITORY_ID = "FBDATA";
	static private final String USERNAME = "REDACTED";
	static private final String PASSWORD = "REDACTED";
	//static private final String TEMPORARY_DIRECTORY = "";
	//NAMESPACE FOR SPARQL QUERIES
	static final String FOAF_NS = "http://xmlns.com/foaf/0.1/";
	static final String FACEBOOKAPI_NS = "http://semantic.ege.edu.tr/Ontology/facebookgraphapi#";
	static final String SOCIALIKE_NS = "http://semantic.ege.edu.tr/Ontology/socialike.owl/";
	static final String MY_FOAF_NS = "http://semantic.ege.edu.tr/Ontology/foaf_proje.owl/";
	static final String DAKICK_NS = "http://semantic.dakick.com/resource/";
	static final String SIM_NS = "http://purl.org/ontology/similarity/";
	private static final String RDFS = "http://www.w3.org/2000/01/rdf-schema#";
	
	//CONNECTING TO ALLEGROGRAPH DB, CREATES A MAKER FOR DAKICK SERVER AND RETURN MAKER OR RETURN NULL
	public AGModel connectAGraph() {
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
	public ConvertUserTable() throws ClassNotFoundException, SQLException
	{
		//Getting ready to user Allegrograph model and MySQL Database db
		db = new FillDatabase();
		//convert();
	}
	public void deleteALL() throws SQLException
	{
		Statement st = db.getCon().createStatement();
		ResultSet result = st.executeQuery("SELECT * FROM user");
		//ResultSet resultCount = st.executeQuery("SELECT COUNT(*) AS numberCount FROM user");
		//if(resultCount.next())
		//	System.out.println("Total number of users : "+resultCount.getString("numberCount"));
		
		//For each user in user table
		while(result.next())
		{
			 model = connectAGraph();
			 Statement st2 = db.getCon().createStatement();
			 String facebookID = result.getString("uid");
			 String fullName = result.getString("name");
			
			 //Creating ontology structures
			 Resource user = model.createResource("http://semantic.ege.edu.tr/Ontology/socialike.owl/"+facebookID);
			 Property foafFirstName = model.getProperty("http://semantic.ege.edu.tr/Ontology/foaf_proje.owl/firstName");
			 Property foafSurname = model.getProperty("http://semantic.ege.edu.tr/Ontology/foaf_proje.owl/surName");
			
			 String[] elements = fullName.split(" ");
			 //Checking these lists are null or not
			 if(elements[0] != null)
			 {
				String nameText = elements[0];
			 	Literal name = model.createLiteral(nameText);
			 	model.add(user, foafFirstName, name);
			 }
			 else if (elements[1] != null)
			 {
				String surnameText = elements[1];
			 	Literal surname = model.createLiteral(surnameText);
			 	model.add(user, foafSurname, surname);
			 }
			 
			 //Removing these structures from the model
			 model.remove(user, RDF.type,model.getResource(FOAF_NS+"Person"));
			 
			 Property foafKnows = model.getProperty("http://semantic.ege.edu.tr/Ontology/foaf_proje.owl/knows");
			 ResultSet resultFriend = st2.executeQuery("SELECT uid2 FROM friend WHERE uid1 = "+facebookID);
			 //Adding friends of the user into model
			 while(resultFriend.next())
			 {
				 String friendID = resultFriend.getString("uid2");
				 Resource friend = model.createResource("http://semantic.ege.edu.tr/Ontology/socialike.owl/"+friendID);
				 model.remove(user,foafKnows,friend);
			 }
			 System.out.println("Person with ID "+facebookID+" is added");
			 String interests = result.getString("interests");
			 if((interests != null)&&(!interests.isEmpty())&&(interests != ""))
			 {
				 String[] interestsArray = interests.split(",");
				 
				 Property topic_interest = model.getProperty(FOAF_NS+"topic_interest");
				 for(int i = 0; i < interestsArray.length;i++)
				 {
					 //Before adding we need to check for Allegrograph entity exists or not
					 ArrayList<RDFNode> matchedEntities = freeTextMatch(interestsArray[i],model);
					 if(!(matchedEntities == null))
						 if(!matchedEntities.isEmpty())
							 //We need to add the most relevant entity returned from AllegroGraph
							 //It is not the most relavant, it is the first one only.
							 for(int j = 0; j < matchedEntities.size();j++)
								 model.remove(user, topic_interest, matchedEntities.get(j));
				 }
			 }
		}
	}
	public void convertFOAFWithNoSemantification() throws SQLException {
		Statement st = db.getCon().createStatement();
		ResultSet result = st.executeQuery("SELECT * FROM user");
		//ResultSet resultCount = st.executeQuery("SELECT COUNT(*) AS numberCount FROM user");
		//if(resultCount.next())
		//	System.out.println("Total number of users : "+resultCount.getString("numberCount"));
		
		//For each user in user table
		while(result.next())
		{
			 model = connectAGraph();
			 Statement st2 = db.getCon().createStatement();
			 String facebookID = result.getString("uid");
			 String fullName = result.getString("name");
			
			 //Creating ontology structures
			 Resource user = model.createResource("http://semantic.ege.edu.tr/Ontology/socialike.owl/"+facebookID);
			 Property foafFirstName = model.getProperty(FOAF_NS+"firstName");
			 Property foafSurname = model.getProperty(FOAF_NS+"surName");
			
			 String[] elements = fullName.split(" ");
			 //Checking these lists are null or not
			 if(elements.length > 3)
			 {
				 //If the name is more than 3 words, last word is taken as surname, other words is taken as name
				 String nameText="";
				 for(int i=0; i < elements.length-1; i++)
					 if(elements[i] != null)
						 nameText += elements[i]+" ";
				 if(nameText != "")
				 {
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
				 if(elements[elements.length-1] != null)
				 {
					 String surnameText = elements[elements.length-1];
					 Literal surname = model.createLiteral(surnameText);
					 model.add(user, foafSurname, surname);
				 }
 			 }
			 else if(elements.length == 3)
			 {
				 if((elements[0] != null)&&(elements[1]!= null))
				 {
					 String nameText = elements[0]+" "+elements[1];
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
				 else if ((elements[1] == null) && elements[0]!= null)
				 {
					 String nameText = elements[0];
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
				 if(elements[2] != null)
				 {
					 String surnameText = elements[2];
					 Literal surname = model.createLiteral(surnameText);
					 model.add(user, foafSurname, surname);
				 }
				 
			 }else if(elements.length == 2)
			 {
				 if((elements[0] != null))
				 {
					 String nameText = elements[0];
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
				 if(elements[1] != null)
				 {
					 String surnameText = elements[1];
					 Literal surname = model.createLiteral(surnameText);
					 model.add(user, foafSurname, surname);
				 }
			 } else if (elements.length == 1)
			 {
				 if((elements[0] != null))
				 {
					 String nameText = elements[0];
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
			 }
			 //Adding these structures into model
			 model.add(user, RDF.type,model.getResource(FOAF_NS+"Person"));
			 
			 Property foafKnows = model.getProperty(FOAF_NS+"knows");
			 ResultSet resultFriend = st2.executeQuery("SELECT uid2 FROM friend WHERE uid1 = "+facebookID);
			 //Adding friends of the user into model
			 while(resultFriend.next())
			 {
				 String friendID = resultFriend.getString("uid2");
				 Resource friend = model.createResource("http://semantic.ege.edu.tr/Ontology/socialike.owl/"+friendID);
				 model.add(user,foafKnows,friend);
			 }
			 System.out.println("Person with ID "+facebookID+" is added");
			 String interests = result.getString("interests");
			 if((interests != null)&&(!interests.isEmpty())&&(interests != ""))
			 {
				 String[] interestsArray = interests.split(",");
				 
				 Property topic_interest = model.getProperty(FOAF_NS+"topic_interest");
				 for(int i = 0; i < interestsArray.length;i++)
				 {
						String userInterest = interestsArray[i]; 
						userInterest = userInterest.replaceAll("[^\\p{ASCII}]", "");
						userInterest = userInterest.replaceAll("\\p{M}", "");
						userInterest = userInterest.replaceAll("\\.", "");
						userInterest = userInterest.replaceAll("\\:", "");
						userInterest = userInterest.replaceAll("\\s+","_");
						//userInterest = userInterest.replaceAll("\\(+","");
						//userInterest = userInterest.replaceAll("\\)+","");
						userInterest = userInterest.replaceAll("[0-9]","");
						userInterest = userInterest.replaceAll("[-:(].*?[)@]", "");
						userInterest = userInterest.replaceAll("\\@", "");
						userInterest = userInterest.replaceAll("\\-", "");
						userInterest = userInterest.replaceAll("\\&", "");
						userInterest = userInterest.replaceAll("\\!", "");
						userInterest = userInterest.replaceAll("\"", "");
						userInterest = userInterest.replaceAll("\\|", "");
						userInterest = userInterest.replaceAll("\\;", "");
						userInterest = userInterest.replaceAll("\\?", "");
						userInterest = userInterest.replaceAll("\\>", "");
						userInterest = userInterest.replaceAll("\\<", "");
					 model.add(user, topic_interest, model.getResource("http://semantic.ege.edu.tr/Ontology/socialike.owl/"+userInterest));
					 model.add(model.getResource("http://semantic.ege.edu.tr/Ontology/socialike.owl/"+userInterest), model.getProperty(DAKICK_NS+"name"), interestsArray[i]);
				 }
			 }			 
			 String movies = result.getString("movies");
			 if((movies != null)&&(!movies.isEmpty())&&(movies != ""))
			 {
				 String[] movieArray = movies.split(",");
				 Property topic_interest = model.getProperty(FOAF_NS+"topic_interest");
				 for(int i = 0; i < movieArray.length;i++)
				 {
					 String userInterest = movieArray[i]; 
						userInterest = userInterest.replaceAll("[^\\p{ASCII}]", "");
						userInterest = userInterest.replaceAll("\\p{M}", "");
						userInterest = userInterest.replaceAll("\\.", "");
						userInterest = userInterest.replaceAll("\\:", "");
						userInterest = userInterest.replaceAll("\\s+","");
						//userInterest = userInterest.replaceAll("\\(+","");
						//userInterest = userInterest.replaceAll("\\)+","");
						userInterest = userInterest.replaceAll("[0-9]","");
						userInterest = userInterest.replaceAll("[-:(].*?[)@]", "");
						userInterest = userInterest.replaceAll("\\@", "");
						userInterest = userInterest.replaceAll("\\-", "");
						userInterest = userInterest.replaceAll("\\&", "");
						userInterest = userInterest.replaceAll("\\!", "");
						userInterest = userInterest.replaceAll("\"", "");
						userInterest = userInterest.replaceAll("\\|", "");
						userInterest = userInterest.replaceAll("\\;", "");
						userInterest = userInterest.replaceAll("\\?", "");
						userInterest = userInterest.replaceAll("\\>", "");
						userInterest = userInterest.replaceAll("\\<", "");
					model.add(user, topic_interest, model.getResource("http://semantic.ege.edu.tr/Ontology/socialike.owl/"+userInterest));
					model.add(model.getResource("http://semantic.ege.edu.tr/Ontology/socialike.owl/"+userInterest), model.getProperty(DAKICK_NS+"name"), movieArray[i]);
				 }
			 }
			 String music = result.getString("music");
			 if((music != null)&&(!music.isEmpty())&&(music != ""))
			 {
				 String[] musicArray = music.split(",");
				 
				 Property topic_interest = model.getProperty(FOAF_NS+"topic_interest");
				 for(int i = 0; i < musicArray.length;i++)
				 {
					 String userInterest = musicArray[i]; 
						userInterest = userInterest.replaceAll("[^\\p{ASCII}]", "");
						userInterest = userInterest.replaceAll("\\p{M}", "");
						userInterest = userInterest.replaceAll("\\.", "");
						userInterest = userInterest.replaceAll("\\:", "");
						userInterest = userInterest.replaceAll("\\s+","");
						//userInterest = userInterest.replaceAll("\\(+","");
						//userInterest = userInterest.replaceAll("\\)+","");
						userInterest = userInterest.replaceAll("[0-9]","");
						userInterest = userInterest.replaceAll("[-:(].*?[)@]", "");
						userInterest = userInterest.replaceAll("\\@", "");
						userInterest = userInterest.replaceAll("\\-", "");
						userInterest = userInterest.replaceAll("\\&", "");
						userInterest = userInterest.replaceAll("\\!", "");
						userInterest = userInterest.replaceAll("\"", "");
						userInterest = userInterest.replaceAll("\\|", "");
						userInterest = userInterest.replaceAll("\\;", "");
						userInterest = userInterest.replaceAll("\\?", "");
						userInterest = userInterest.replaceAll("\\>", "");
						userInterest = userInterest.replaceAll("\\<", "");
					model.add(user, topic_interest, model.getResource("http://semantic.ege.edu.tr/Ontology/socialike.owl/"+userInterest));
					 model.add(model.getResource("http://semantic.ege.edu.tr/Ontology/socialike.owl/"+userInterest), model.getProperty(DAKICK_NS+"name"), musicArray[i]);
				 }
			 }
			 String sports = result.getString("sports");
			 if((sports != null)&&(!sports.isEmpty())&&(sports != ""))
			 {
				 String[] sportsArray = sports.split(",");
				 
				 Property topic_interest = model.getProperty(FOAF_NS+"topic_interest");
				 for(int i = 0; i < sportsArray.length;i++)
				 {
					 String userInterest = sportsArray[i]; 
						userInterest = userInterest.replaceAll("[^\\p{ASCII}]", "");
						userInterest = userInterest.replaceAll("\\p{M}", "");
						userInterest = userInterest.replaceAll("\\.", "");
						userInterest = userInterest.replaceAll("\\:", "");
						userInterest = userInterest.replaceAll("\\s+","");
						//userInterest = userInterest.replaceAll("\\(+","");
						//userInterest = userInterest.replaceAll("\\)+","");
						userInterest = userInterest.replaceAll("[0-9]","");
						userInterest = userInterest.replaceAll("[-:(].*?[)@]", "");
						userInterest = userInterest.replaceAll("\\@", "");
						userInterest = userInterest.replaceAll("\\-", "");
						userInterest = userInterest.replaceAll("\\&", "");
						userInterest = userInterest.replaceAll("\\!", "");
						userInterest = userInterest.replaceAll("\"", "");
						userInterest = userInterest.replaceAll("\\|", "");
						userInterest = userInterest.replaceAll("\\;", "");
						userInterest = userInterest.replaceAll("\\?", "");
						userInterest = userInterest.replaceAll("\\>", "");
						userInterest = userInterest.replaceAll("\\<", "");
					model.add(user, topic_interest, model.getResource("http://semantic.ege.edu.tr/Ontology/socialike.owl/"+userInterest));
					 model.add(model.getResource("http://semantic.ege.edu.tr/Ontology/socialike.owl/"+userInterest), model.getProperty(DAKICK_NS+"name"), sportsArray[i]);
				 }
			 }
			 String tv = result.getString("tv");
			 if((tv != null)&&(!tv.isEmpty())&&(tv != ""))
			 {
				 String[] tvArray = tv.split(",");
				 
				 Property topic_interest = model.getProperty(FOAF_NS+"topic_interest");
				 for(int i = 0; i < tvArray.length;i++)
				 {
					 String userInterest = tvArray[i]; 
						userInterest = userInterest.replaceAll("[^\\p{ASCII}]", "");
						userInterest = userInterest.replaceAll("\\p{M}", "");
						userInterest = userInterest.replaceAll("\\.", "");
						userInterest = userInterest.replaceAll("\\:", "");
						userInterest = userInterest.replaceAll("\\s+","");
						//userInterest = userInterest.replaceAll("\\(+","");
						//userInterest = userInterest.replaceAll("\\)+","");
						userInterest = userInterest.replaceAll("[0-9]","");
						userInterest = userInterest.replaceAll("[-:(].*?[)@]", "");
						userInterest = userInterest.replaceAll("\\@", "");
						userInterest = userInterest.replaceAll("\\-", "");
						userInterest = userInterest.replaceAll("\\&", "");
						userInterest = userInterest.replaceAll("\\!", "");
						userInterest = userInterest.replaceAll("\"", "");
						userInterest = userInterest.replaceAll("\\|", "");
						userInterest = userInterest.replaceAll("\\;", "");
						userInterest = userInterest.replaceAll("\\?", "");
						userInterest = userInterest.replaceAll("\\>", "");
						userInterest = userInterest.replaceAll("\\<", "");
					model.add(user, topic_interest, model.getResource("http://semantic.ege.edu.tr/Ontology/socialike.owl/"+userInterest));
					 model.add(model.getResource("http://semantic.ege.edu.tr/Ontology/socialike.owl/"+userInterest), model.getProperty(DAKICK_NS+"name"), tvArray[i]);
				 }
			 }
		}
	}
	private void semantify(Resource user, String interests) {
		if((interests != null)&&(!interests.isEmpty())&&(interests != ""))
		 {
			 String[] interestsArray = interests.split(",");
			 
			 Property topic_interest = model.getProperty("http://xmlns.com/foaf/0.1/topic_interest");
			 
			 for(int i = 0; i < interestsArray.length;i++)
			 {
				 
				 //Before adding we need to check for Allegrograph entity exists or not??
				 ArrayList<RDFNode> matchedEntities = freeTextMatch(interestsArray[i],model);
				 if(!(matchedEntities.get(0) == null)&& !matchedEntities.isEmpty())
				 {
						 //We need to add the most relevant entity returned from AllegroGraph
						 //It is not the most relavant, it is the first one only.
						 //for(int j = 0; j < matchedEntities.size();j++)
					 	model.add(user, topic_interest, matchedEntities.get(0));
					 	System.out.println("<"+user.toString()+" has preference <"+matchedEntities.get(0)+">");
					 	//To catch how this matched entity is added to profile we need to add a new property 
					 	//model.add()
				 }
				 //Search DBpedia
				 ArrayList<RDFNode> matchedDBpediaEntities = searchDBpediaABOXTBOXSeperated(interestsArray[i]);
				 String[] schemes = {"http","https"};
				 UrlValidator urlValidator = new UrlValidator(schemes);
				 if(!(matchedDBpediaEntities == null)&& !matchedDBpediaEntities.isEmpty())
				 {
						//We need to add the most relevant entity returned from AllegroGraph
						//It is not the most relavant, it is the first one only.
					
					 	if(urlValidator.isValid(matchedDBpediaEntities.get(0).toString()))
					 	{
					 		try {
					 			model.add(user, topic_interest, matchedDBpediaEntities.get(0));
					 			System.out.println("<"+user.toString()+"> has preference <"+matchedDBpediaEntities.get(0)+">");
					 			//getTBOX(matchedDBpediaEntities); 
					 		}catch(Exception e)
					 		{
					 			e.printStackTrace();
					 		}
					 	}
				 }
				//What if there is no match of interest in these datasets?	 	
				//model.add(user, topic_interest, interestsArray[i]);
				//System.out.println("Person with ID "+facebookID+" has interests "+interestsArray[i]+" added");
			 }
		 }
	}
	public void getAllTBOXFromDBpedia()
	{
		model = connectAGraph();
		int counter = 0;
		//Get all DBpedia Preferences
		//String queryStringTopicInterest = "SELECT DISTINCT ?o { ?s foaf:topic_interest ?o . FILTER(regex(str(?o),\"http://dbpedia.org/\"))}";
		String queryStringTopicInterest = "# Non-Sematified DBpedia Resources\r\n" + 
				"SELECT ?o { ?oo foaf:topic_interest ?page. ?page rdf:type fb:Page. ?page rdf:type ?o. FILTER(regex(str(?o),\"^http://dbpedia.org\")) FILTER NOT EXISTS{?o ?mm ?pp.}}";
		AGQuery sparql = AGQueryFactory.create(queryStringTopicInterest);
		QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
		try {
			
			com.hp.hpl.jena.query.ResultSet results = qe.execSelect();
			while (results.hasNext()) {
				counter++;
				QuerySolution next = results.next();
				RDFNode o = next.get("o");
				String pageQueryString = "ASK {" + 
						"  <"+o+"> rdf:type ?k." + 
						"}  ";
				AGQuery askSparql = AGQueryFactory.create(pageQueryString);
				QueryExecution basicSimQE = AGQueryExecutionFactory.create(askSparql, model);
				//Check if there is already a page with that ID
				if(!basicSimQE.execAsk())
				{
					getABOX(o);
					getTBOX(o);
					System.out.println(counter+") DBpedia entity <"+o.toString()+"> has TBOX added.");
				}
				
			}
		}catch(Exception e)
		{
			System.out.println(e.toString());
		}
		return;
	}
	private void getABOX(RDFNode matchedDBpediaEntities) {
		String queryString = "PREFIX dbo:<http://dbpedia.org/ontology/>" + 
			 "PREFIX : <http://dbpedia.org/resource/>" + 
			 "PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#/>"+  
			 "SELECT DISTINCT ?o WHERE"
			 + "{"
			 		+"<"+matchedDBpediaEntities+"> <http://www.w3.org/1999/02/22-rdf-syntax-ns#type> ?o.\r\n" 
			 + "}";
		QueryExecution qe = new QueryEngineHTTP("http://dbpedia.org/sparql", queryString);
		try {
			// Set the DBpedia specific timeout.
			((QueryEngineHTTP)qe).addParam("timeout", "10000") ;
			com.hp.hpl.jena.query.ResultSet results = qe.execSelect();
			String[] schemesDBpedia = {"http","https"};
			UrlValidator urlValidatorDBpedia = new UrlValidator(schemesDBpedia);
			Resource derivativeClass = model.getResource(matchedDBpediaEntities.toString());
			while (results.hasNext()) {
				QuerySolution dbpediaResult = results.next();
				RDFNode o = dbpediaResult.get("o");
				if(urlValidatorDBpedia.isValid(o.toString()))
				{
					//This is where the meta graph will be added to the model
					//first it is needed to be added to the model or not
					//if(model.containsResource(s))
					String pageQueryString = "ASK {" + 
							"  <"+derivativeClass+"> rdf:type <"+o+">." + 
							"}  ";
					AGQuery askSparql = AGQueryFactory.create(pageQueryString);
					QueryExecution basicSimQE = AGQueryExecutionFactory.create(askSparql, model);
					//Check if there is already a page with that ID
					if(!basicSimQE.execAsk())
					{
						model.add(derivativeClass,com.hp.hpl.jena.vocabulary.RDF.type,o);	
						
						//derivativeClass = (Resource) s;
						//System.out.println("DBpedia information : <"+derivativeClass.toString()+"> <"+com.hp.hpl.jena.vocabulary.RDF.type+"> <"+o.toString()+"> is added");
				
					}
				}
			}

		}
		catch(Exception e)
		{
			e.printStackTrace();
		}
	}
	private void getTBOX(RDFNode matchedDBpediaEntities) {
		String queryString = "PREFIX dbo:<http://dbpedia.org/ontology/>" + 
			 "PREFIX : <http://dbpedia.org/resource/>" + 
			 "PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#/>"+  
			 "SELECT DISTINCT ?s1 ?o WHERE"
			 + "{"
			 		+"<"+matchedDBpediaEntities+"> (<http://www.w3.org/2000/01/rdf-schema#subClassOf>|<http://www.w3.org/1999/02/22-rdf-syntax-ns#type>)* ?o.\r\n" + 
			 		"?s1 <http://www.w3.org/2000/01/rdf-schema#subClassOf> ?o. \r\n" 
			 		+"FILTER(!regex(?o,\"^http://www.wikidata.org/\"))"
			 + "}";
		QueryExecution qe = new QueryEngineHTTP("http://dbpedia.org/sparql", queryString);
		try {
			// Set the DBpedia specific timeout.
			((QueryEngineHTTP)qe).addParam("timeout", "10000") ;
			com.hp.hpl.jena.query.ResultSet results = qe.execSelect();
			String[] schemesDBpedia = {"http","https"};
			UrlValidator urlValidatorDBpedia = new UrlValidator(schemesDBpedia);
			//Resource derivativeClass = model.getResource(matchedDBpediaEntities.toString());
			while (results.hasNext()) {
				QuerySolution dbpediaResult = results.next();
				RDFNode s = dbpediaResult.get("s1");
				RDFNode o = dbpediaResult.get("o");
				if(urlValidatorDBpedia.isValid(s.toString()))
				{
					String pageQueryString = "ASK {" + 
							"  <"+s+"> rdfs:subClassOf <"+o+">." + 
							"}  ";
					AGQuery askSparql = AGQueryFactory.create(pageQueryString);
					QueryExecution basicSimQE = AGQueryExecutionFactory.create(askSparql, model);
					//Check if there is already a page with that ID
					if(!basicSimQE.execAsk())
					{
						//This is where the meta graph will be added to the model
						//first it is needed to be added to the model or not
						//if(model.containsResource(s))
						model.add((Resource) s,com.hp.hpl.jena.vocabulary.RDFS.subClassOf,o);	
						//derivativeClass = (Resource) s;
						//System.out.println("DBpedia information : <"+s.toString()+"> <"+com.hp.hpl.jena.vocabulary.RDFS.subClassOf+"> <"+o.toString()+"> is added");
				
					}
				}
			}

		}
		catch(Exception e)
		{
			e.printStackTrace();
		}
	}
	/*This is the method that query free index searches on the AllegroGraph model given
	 * and returned the most relevant results in return.
	 */
	public ArrayList<RDFNode> freeTextMatch(String userInterest, AGModel model) {

		ArrayList<RDFNode> returnedResults = new ArrayList<RDFNode>();
//		final Charset cp1252 = Charset.forName("windows-1252");
//		byte[] windows1252Bytes = _userInterest.getBytes(cp1252);
//		final Charset utf8 = Charset.forName("UTF-8");
//		String userInterest = new String(windows1252Bytes, utf8);
		userInterest = userInterest.replaceAll("\"","");
		String queryString = "PREFIX dakick: <http://semantic.dakick.com/resource/>"
				+ "PREFIX fti: <http://franz.com/ns/allegrograph/2.2/textindex/>"
				+ "SELECT ?interest (COUNT(?interest)AS?ss){  ?interest fti:match \"'"+userInterest+"'\".\r\n"  
				+ "}"
				+ "GROUP BY  ?interest " + 
				"ORDER BY DESC (?ss)";
		AGQuery sparql = AGQueryFactory.create(queryString);
		QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
		try {
			com.hp.hpl.jena.query.ResultSet results = qe.execSelect();
			if (results.hasNext()) {
				QuerySolution result = results.next();
				RDFNode s = result.get("interest");
				returnedResults.add(s);
			}
		}catch(Exception e)
		{
			e.printStackTrace();
		}
		finally {
			qe.close();
		}
		return returnedResults;
	}
	/* This method needs to be revoked. There are missing Pages without any information if page_fan_detailed table is
	 * queried. It has 704 unique users and 37476 unique Facebook Pages. page_fan_detailed2 table has 333 unique users 
	 * and 19239 unique Facebook Pages. 
	 */
	public void connectPages2People()
	{
		Statement st;
		try {
			st = db.getCon().createStatement();
			ResultSet result = st.executeQuery("SELECT * FROM page_fan_detailed2");
			while(result.next())
			{
				model = connectAGraph();
				
				String page_id = result.getString("Page_id");
				String user_id = result.getString("uid");
				
				//If there is a page then it will be added
				//First solution is to use ASK queries, that the page is valid if it has FB:Page as rdf:type
				String pageQueryString = "ASK {" + 
						"  <http://semantic.ege.edu.tr/Ontology/facebookgraphapi#"+page_id+"> rdf:type <http://semantic.ege.edu.tr/Ontology/facebookgraphapi#Page>." + 
						"}  ";
				AGQuery prefSparql = AGQueryFactory.create(pageQueryString);
				QueryExecution pageQE = AGQueryExecutionFactory.create(prefSparql, model);
				if(pageQE.execAsk())
				{
					//Get the page resource
					Resource page = model.getResource(FACEBOOKAPI_NS+page_id);
					//Add connection to user and page 
					Property interestProperty = model.getProperty(FOAF_NS+"topic_interest");
					Resource user = model.getResource(SOCIALIKE_NS+user_id);
					model.add(user, interestProperty, page);
				}
				else {
				}
				
			}
		}
		catch(Exception e)
		{
			System.out.print(e.toString());
		}
	}
	public void offlineConvertion()
	{
		Statement st;
		try {
			st = db.getCon().createStatement();
			ResultSet result = st.executeQuery("SELECT * FROM page");
			ArrayList <Category> categoryList = new ArrayList<Category>();
			while(result.next())
			{
				
				String categories = result.getString("categories");
				if(categories != "")
				{
					
					String [] categoriesSplit = categories.split("\\W");
					for(int j = 0; j < categoriesSplit.length;j++)
					{
						 
						if(categoriesSplit[j].equals("id") || categoriesSplit[j] == " id" || categoriesSplit[j] == "id")
						{
							String categoryName = "";
							for(int l = j+4; l < categoriesSplit.length && categoriesSplit[l]!=" " && !categoriesSplit[l].isEmpty() && categoriesSplit[l]!= null ; l++)
									categoryName += categoriesSplit[l]+" ";
							if(j+ 4 > categoriesSplit.length)
								System.out.println("This is where index is out of bounds");
							Category newCategory = new Category(categoriesSplit[j+1], categoryName);
							if(!categoryList.contains(newCategory))
								categoryList.add(newCategory);
						}
						 
					}
				}
			}
			System.out.print("End of Converting Categories");
		}
		catch(Exception e)
		{
			System.out.print(e.toString());			
		}
	}
	public void convertPreferences() throws MalformedURLException
	{
		Statement st;
		try {
			st = db.getCon().createStatement();
			ResultSet result = st.executeQuery("SELECT * FROM page");
			while(result.next())
			{
				 model = connectAGraph();
				 //Creating the page from DB 
				 String pageID = result.getString("page_id");
				 String about = result.getString("about");
				 String pageName = result.getString("name");
				 String categories = result.getString("categories");
				 String description = result.getString("description");
				 String page_urlString = result.getString("page_url");
				 String type = result.getString("type");
				 PageTypeImp pageType = new PageTypeImp();
				 pageType.setTypeName(type);
				 pageType.getInfo();
				 
				 //CONVERT CATEGORY LIST TO INDIVIDUALS
				 ArrayList <Category> categoryList = new ArrayList<Category>();
				 String [] categoriesSplit = categories.split("\\W");
				 for(int j = 0; j < categoriesSplit.length;j++)
				 {
					 if(categoriesSplit[j].equals("id") || categoriesSplit[j] == " id" || categoriesSplit[j] == "id")
					 {
							String categoryName = "";
							for(int l = j+4; l < categoriesSplit.length && categoriesSplit[l]!=" " && !categoriesSplit[l].isEmpty() && categoriesSplit[l]!= null ; l++)
									categoryName += categoriesSplit[l]+" ";
							if(j + 4 > categoriesSplit.length)
								System.out.println("This is where index is out of bounds");
							Category newCategory = new Category(categoriesSplit[j+1], categoryName);
							if(!categoryList.contains(newCategory))
								categoryList.add(newCategory);
					}
				 }
				
				 //Creating ontology structures
				 //CREATE PAGE RESOURCE
				 Resource pageInd = model.createResource("http://semantic.ege.edu.tr/Ontology/facebookgraphapi#"+pageID);
				 model.add(pageInd, RDF.type,model.getResource(FACEBOOKAPI_NS+"Page"));
				 System.out.println("Page "+ pageInd.getURI() +" created.");
				 if(pageID.contains("0 /*REDACTED_ID*/") || pageID == "0 /*REDACTED_ID*/")
				 {
					 System.out.print("This is where it blows");
				 }
				 
				 //Add Description
				 Property descriptionAnnotation = model.getProperty("http://purl.org/dc/elements/1.1/description");
				 //We need to trim the description due to length
				 if(description.length() > 100)
				 {
					 description = description.substring(0,100);
				 }
				 model.add(pageInd, descriptionAnnotation, description);
				 
				 //Add about
				 Property aboutAnnotation = model.getProperty(RDFS+"comment");
				 model.add(pageInd,aboutAnnotation,about);
				 
				 //Add name to page
				 //There needs to be page name must be checked in order to remove blanks and other pruning
				 Property nameProperty = model.getProperty(DAKICK_NS+"name");
				 model.add(pageInd, nameProperty, pageName);
				 
				 //Add pageurl
				 Property pageURLProperty = model.getProperty(FACEBOOKAPI_NS+"page_url");
				 model.add(pageInd, pageURLProperty, page_urlString);
				 
				 //CREATE TYPE RESOURCE and ADD IT TO PAGE INDIVIDUAL
				 Resource page_typeInd = model.getResource(FACEBOOKAPI_NS+pageType.getTypeName());
				 if((page_typeInd == null) || (page_typeInd.equals(null)))
				 {
					 //New Page Type Added
					 Resource page_typeNew = model.createResource(FACEBOOKAPI_NS+pageType.getTypeName());
					 //If it is in DAKICK, type is connected.
					//Before adding we need to check for Allegrograph entity exists or not
					 ArrayList<RDFNode> matchedEntities = freeTextMatch(pageType.getTypeName(),model);
					 if(!(matchedEntities == null)&& !matchedEntities.isEmpty())
							 //We need to add the most relevant entity returned from AllegroGraph
							 //It is not the most relavant, it is the first one only.
							 for(int j = 0; j < matchedEntities.size();j++)
								 model.add(pageInd, RDF.type, matchedEntities.get(j));
					 //Again typename must be pruned.
					 model.add(page_typeNew,nameProperty, pageType.getTypeName());
					 System.out.println("Page Type "+ page_typeNew.getURI() +" added.");
					 //Page added
					 model.add(pageInd, RDF.type, page_typeNew);
					 System.out.println("Page "+ pageInd.getURI() +" added.");
				 }else{
					 //There is a Page with the same URI
					 ArrayList<RDFNode> matchedEntities = freeTextMatch(pageType.getTypeName(),model);
					 if(!(matchedEntities == null)&& !matchedEntities.isEmpty())
							 //We need to add the most relevant entity returned from AllegroGraph
							 //It is not the most relavant, it is the first one only.
						 	model.add(pageInd, RDF.type, matchedEntities.get(0));
					 		//What if we add the first 5 relevant are?
						 	/*for(int j = 0; j < matchedEntities.size();j++)
							 {
								 model.add(pageInd, RDF.type, matchedEntities.get(j));
							 }*/
					 //only page added
					 model.add(pageInd, RDF.type, page_typeInd);
					 System.out.println("Page "+ pageName +" added.");
				 }
				 
				 //List Categories and Add them to Allegrograph
				 Iterator<Category> categoryIterator = categoryList.iterator();
				 while(categoryIterator.hasNext())
				 {
					 Category newCategory = categoryIterator.next();
					 Property hasCategories = model.getProperty(FACEBOOKAPI_NS+"hasCategories");
					 //Getting the categories if it exists
					 Resource page_type = model.getResource(FACEBOOKAPI_NS+newCategory.getId());
					 if(page_type != null)
					 {
						 model.add(pageInd, hasCategories, page_type);
					 }else{
						 //If it does not exists, creating one or search inside DAKICK
						 Resource page_typeNew = model.createResource(FACEBOOKAPI_NS+newCategory.getId());
						 model.add(page_typeNew, RDF.type, model.getResource(FACEBOOKAPI_NS+"page_type"));
						 //Here getName defines resources with blank spaces, 
						 //It needs to be fixed with substring value and more further with sub categories
						 model.add(page_typeNew, model.getProperty(FOAF_NS+"name"), newCategory.getName());
						 model.add(pageInd, hasCategories, page_typeNew);
					 }
				 }
			}
		} catch (SQLException e) {
			
			e.printStackTrace();
		}
		
	}
	public void convertPreferenceswithDBpedia() throws MalformedURLException
	{
		Statement st;
		try {
			st = db.getCon().createStatement();
			ResultSet result = st.executeQuery("SELECT * FROM page");
			model = connectAGraph();
			while(result.next())
			{
				 
				 //Creating the page from DB 
				 String pageID = result.getString("page_id");
				 String about = result.getString("about");
				 String pageName = result.getString("name");
				 String categories = result.getString("categories");
				 String description = result.getString("description");
				 String page_urlString = result.getString("page_url");
				 String type = result.getString("type");
				 PageTypeImp pageType = new PageTypeImp();
				 pageType.setTypeName(type);
				 pageType.getInfo();
				 
				 //CONVERT CATEGORY LIST TO INDIVIDUALS
				 ArrayList <Category> categoryList = new ArrayList<Category>();
				 String [] categoriesSplit = categories.split("\\W");
				 for(int j = 0; j < categoriesSplit.length;j++)
				 {
					 if(categoriesSplit[j].equals("id") || categoriesSplit[j] == " id" || categoriesSplit[j] == "id")
					 {
							String categoryName = "";
							for(int l = j+4; l < categoriesSplit.length && categoriesSplit[l]!=" " && !categoriesSplit[l].isEmpty() && categoriesSplit[l]!= null ; l++)
									categoryName += categoriesSplit[l]+" ";
							if(j + 4 > categoriesSplit.length)
								System.out.println("This is where index is out of bounds");
							Category newCategory = new Category(categoriesSplit[j+1], categoryName);
							if(!categoryList.contains(newCategory))
								categoryList.add(newCategory);
					}
				 }
				
				 //Creating Ontology Structures
				 //CREATE PAGE RESOURCE
				 Resource pageInd = model.createResource(FACEBOOKAPI_NS+pageID);
				 //Page is added without any Page information about Facebook Page.
				 model.add(pageInd, RDF.type,model.getResource(FACEBOOKAPI_NS+"Page"));
				 System.out.println("Page "+ pageInd.getURI() +" created.");
				 if(pageID.contains("0 /*REDACTED_ID*/") || pageID == "0 /*REDACTED_ID*/")
				 {
					 System.out.print("This is where it blows");
				 }
				 	
				 //Add Description
				 Property descriptionAnnotation = model.getProperty("http://purl.org/dc/elements/1.1/description");
				 //We need to trim the description due to length
				 if(description.length() > 100)
				 {
					 description = description.substring(0,100);
					 //How description will be ended?
				 }
				 model.add(pageInd, descriptionAnnotation, description);
				 
				 //Add about
				 Property aboutAnnotation = model.getProperty(RDFS+"comment");
				 model.add(pageInd,aboutAnnotation,about);
				 
				 //Add name to page
				 //There needs to be page name must be checked in order to remove blanks and other pruning
				 Property nameProperty = model.getProperty(DAKICK_NS+"name");
				 model.add(pageInd, nameProperty, pageName);
				 
				 //Add pageurl
				 Property pageURLProperty = model.getProperty(FACEBOOKAPI_NS+"page_url");
				 model.add(pageInd, pageURLProperty, page_urlString);
				 
				 //Search DAKICK & DBPEDIA for Page Individual Type
				 ArrayList<RDFNode> matchedDAKICKEntities = freeTextMatch(pageName,model);
				 if(!(matchedDAKICKEntities == null)&& !matchedDAKICKEntities.isEmpty())
				 {
						 //We need to add the most relevant entity returned from AllegroGraph
						 //It is not the most relavant, it is the first one only.
						 //for(int j = 0; j < matchedEntities.size();j++)
							 model.add(pageInd, RDF.type, matchedDAKICKEntities.get(0));
					 
				 }
				 
				//If there is no match in Allegrograph?
				 //Search DBpedia
				 ArrayList<RDFNode> matchedDBpediaEntities = searchDBpedia(pageName,model);
				 if(!(matchedDBpediaEntities == null)&& !matchedDBpediaEntities.isEmpty())
				 {
						//We need to add the most relevant entity returned from AllegroGraph
						//It is not the most relavant, it is the first one only.
					 	model.add(pageInd, RDF.type, matchedDBpediaEntities.get(0));
				 		//What if we add the first 5 relevant are?
					 	/*for(int j = 0; j < matchedEntities.size();j++)
						 {
							 model.add(pageInd, RDF.type, matchedEntities.get(j));
						 }*/
			 
				 }
				 
				 //CREATE TYPE RESOURCE and ADD IT TO PAGE INDIVIDUAL
				 //if (model.containsResource(ResourceFactory.createResource(FACEBOOKAPI_NS+pageType.getTypeName()))) 
				 //Getting the categories if it exists
				String pageTypeQueryString = "ASK { ?s <"+nameProperty+"> '"+pageType.getTypeName()+"'}";
				AGQuery askSparql = AGQueryFactory.create(pageTypeQueryString);
				QueryExecution pageTypeQE = AGQueryExecutionFactory.create(askSparql, model);
				if(!pageTypeQE.execAsk())
				{
					 //New Page Type Added
					 Resource pageTypeNew = model.createResource(FACEBOOKAPI_NS+pageType.getTypeName());
					//If it is in DAKICK, type is connected.
					//Before adding we need to check for Allegrograph entity exists or not
					 ArrayList<RDFNode> matchedDAKICKEntities4PageType = freeTextMatch(pageType.getTypeName(),model);
					 if(!(matchedDAKICKEntities4PageType == null)&& !matchedDAKICKEntities4PageType.isEmpty())
					 {
							 //We need to add the most relevant entity returned from AllegroGraph
							 //It is not the most relavant, it is the first one only.
							 //for(int j = 0; j < matchedEntities.size();j++)
								 model.add(pageTypeNew, RDF.type, matchedDAKICKEntities4PageType.get(0));
						 
					 }
					//If there is no match in Allegrograph?
					 //Search DBpedia
					 ArrayList<RDFNode> matchedDBpediaEntities4PageType = searchDBpedia(pageType.getTypeName(),model);
					 if(!(matchedDBpediaEntities4PageType == null)&& !matchedDBpediaEntities4PageType.isEmpty())
					 {
							//We need to add the most relevant entity returned from AllegroGraph
							//It is not the most relavant, it is the first one only.
						 	model.add(pageTypeNew, RDF.type, matchedDBpediaEntities4PageType.get(0));
					 		//What if we add the first 5 relevant are?
						 	/*for(int j = 0; j < matchedEntities.size();j++)
							 {
								 model.add(pageInd, RDF.type, matchedEntities.get(j));
							 }*/
				 
					 }
					 //Again typename must be pruned.
					 model.add(pageTypeNew,nameProperty, pageType.getTypeName());
					 System.out.println("Page Type "+ pageTypeNew.getURI() +" added.");
					 //Page added
					 model.add(pageInd, RDF.type, pageTypeNew);
					 System.out.println("Page "+ pageInd.getURI() +" added.");
				 }else{
					 //only page added
					 model.add(pageInd, RDF.type, model.getResource(FACEBOOKAPI_NS+pageType.getTypeName()));
					 System.out.println("Page "+ pageName +" added.");
				 }
				 
				 //List Categories and Add them to Allegrograph
				 Iterator<Category> categoryIterator = categoryList.iterator();
				 while(categoryIterator.hasNext())
				 {
					Category newCategory = categoryIterator.next();
					Property hasCategories = model.getProperty(FACEBOOKAPI_NS+"hasCategories");
					 //Getting the categories if it exists
					String categoryQueryString = "ASK {" + 
								"<"+FACEBOOKAPI_NS+newCategory.getId()+"> rdf:type ?o.}";
					AGQuery askSparqlCategoryCheck = AGQueryFactory.create(categoryQueryString);
					QueryExecution categoryQE = AGQueryExecutionFactory.create(askSparqlCategoryCheck, model);
					if(categoryQE.execAsk())
					{
						Resource categoryInd = model.getResource(FACEBOOKAPI_NS+newCategory.getId());
						model.add(pageInd, hasCategories, categoryInd);
					}else{
						 //If it does not exists, creating one and search it in DAKICK & DBPEDIA
						 Resource categoryIndTypeNew = model.createResource(FACEBOOKAPI_NS+newCategory.getId());
						 //Before adding we need to check for Allegrograph entity exists or not
						 ArrayList<RDFNode> matchedDAKICKEntities4Category = freeTextMatch(newCategory.getName(),model);
						 if(!(matchedDAKICKEntities4Category == null)&& !matchedDAKICKEntities4Category.isEmpty())
						 {
							//We need to add the most relevant entity returned from AllegroGraph
							//It is not the most relavant, it is the first one only.
							 model.add(categoryIndTypeNew, RDF.type, matchedDAKICKEntities4Category.get(0));
						 }
						 //If there is no match in Allegrograph?
						 //Search DBpedia
						 ArrayList<RDFNode> matchedDBpediaEntities4Category = searchDBpedia(newCategory.getName(),model);
						 if(!(matchedDBpediaEntities4Category == null)&& !matchedDBpediaEntities4Category.isEmpty())
						 {
								//We need to add the most relevant entity returned from AllegroGraph
								//It is not the most relavant, it is the first one only.
							 	model.add(categoryIndTypeNew, RDF.type, matchedDBpediaEntities4Category.get(0));
						 		//What if we add the first 5 relevant are?
							 	/*for(int j = 0; j < matchedEntities.size();j++)
								 {
									 model.add(pageInd, RDF.type, matchedEntities.get(j));
								 }*/
						 }
						 
						 //Again category typename must be pruned.
						 model.add(categoryIndTypeNew,nameProperty, newCategory.getName());
						 System.out.println("Category Type "+ categoryIndTypeNew.getURI() +" added.");
						 //Category added
						 model.add(pageInd, hasCategories, categoryIndTypeNew);
						 System.out.println("Page "+ pageInd.getURI() +" added.");
					 }
				 }
			}
		} catch (SQLException e) {
			
			e.printStackTrace();
		}
	}
	public void convertPreferenceswithDBpediaWithMetaClasses() throws MalformedURLException
	{
		Statement st;
		try {
			st = db.getCon().createStatement();
			ResultSet result = st.executeQuery("SELECT * FROM page");
			model = connectAGraph();
			while(result.next())
			{
				 
				 //Creating the page from DB 
				 String pageID = result.getString("page_id");
				 String about = result.getString("about");
				 String pageName = result.getString("name");
				 String categories = result.getString("categories");
				 String description = result.getString("description");
				 String page_urlString = result.getString("page_url");
				 String type = result.getString("type");
				 PageTypeImp pageType = new PageTypeImp();
				 pageType.setTypeName(type);
				 pageType.getInfo();
				 
				 //CONVERT CATEGORY LIST TO INDIVIDUALS
				 ArrayList <Category> categoryList = new ArrayList<Category>();
				 String [] categoriesSplit = categories.split("\\W");
				 for(int j = 0; j < categoriesSplit.length;j++)
				 {
					 if(categoriesSplit[j].equals("id") || categoriesSplit[j] == " id" || categoriesSplit[j] == "id")
					 {
							String categoryName = "";
							for(int l = j+4; l < categoriesSplit.length && categoriesSplit[l]!=" " && !categoriesSplit[l].isEmpty() && categoriesSplit[l]!= null ; l++)
									categoryName += categoriesSplit[l]+" ";
							if(j + 4 > categoriesSplit.length)
								System.out.println("This is where index is out of bounds");
							Category newCategory = new Category(categoriesSplit[j+1], categoryName);
							if(!categoryList.contains(newCategory))
								categoryList.add(newCategory);
					}
				 }
				
				 //Creating Ontology Structures
				 //CREATE PAGE RESOURCE
				 Resource pageInd = model.createResource(FACEBOOKAPI_NS+pageID);
				 //Page is added without any Page information about Facebook Page.
				 model.add(pageInd, RDF.type,model.getResource(FACEBOOKAPI_NS+"Page"));
				 System.out.println("Page "+ pageInd.getURI() +" created.");
				 if(pageID.contains("0 /*REDACTED_ID*/") || pageID == "0 /*REDACTED_ID*/")
				 {
					 System.out.print("This is where it blows");
				 }
				 	
				 //Add Description
				 Property descriptionAnnotation = model.getProperty("http://purl.org/dc/elements/1.1/description");
				 //We need to trim the description due to length
				 if(description.length() > 100)
				 {
					 description = description.substring(0,100);
					 //How description will be ended?
				 }
				 model.add(pageInd, descriptionAnnotation, description);
				 
				 //Add about
				 Property aboutAnnotation = model.getProperty(RDFS+"comment");
				 model.add(pageInd,aboutAnnotation,about);
				 
				 //Add name to page
				 //There needs to be page name must be checked in order to remove blanks and other pruning
				 Property nameProperty = model.getProperty(DAKICK_NS+"name");
				 model.add(pageInd, nameProperty, pageName);
				 
				 //Add pageurl
				 Property pageURLProperty = model.getProperty(FACEBOOKAPI_NS+"page_url");
				 model.add(pageInd, pageURLProperty, page_urlString);
				 
				 //Search DAKICK & DBPEDIA for Page Individual Type
				 ArrayList<RDFNode> matchedDAKICKEntities = freeTextMatch(pageName,model);
				 if(!(matchedDAKICKEntities == null)&& !matchedDAKICKEntities.isEmpty())
				 {
						 //We need to add the most relevant entity returned from AllegroGraph
						 //It is not the most relavant, it is the first one only.
						 //for(int j = 0; j < matchedEntities.size();j++)
							 model.add(pageInd, RDF.type, matchedDAKICKEntities.get(0));
					 
				 }
				 //Search DBpedia
				 ArrayList<RDFNode> matchedDBpediaEntities = searchDBpedia(pageName,model);
				 if(!(matchedDBpediaEntities == null)&& !matchedDBpediaEntities.isEmpty())
				 {
						//We need to add the most relevant entity returned from AllegroGraph
						//It is not the most relavant, it is the first one only.
					 	model.add(pageInd, RDF.type, matchedDBpediaEntities.get(0));
				 		//What if we add the first 5 relevant are?
					 	/*for(int j = 0; j < matchedEntities.size();j++)
						 {
							 model.add(pageInd, RDF.type, matchedEntities.get(j));
						 }*/
					 	String queryString = "PREFIX dbo:<http://dbpedia.org/ontology/>" + 
								 "PREFIX : <http://dbpedia.org/resource/>" + 
								 "PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#/>"+  
								 "SELECT ?metaClass WHERE"
								 + "{"
								 		+"<"+matchedDBpediaEntities.get(0)+"> rdfs:subClassOf* ?metaClass."
								 + "}";
					 	QueryExecution qe = new QueryEngineHTTP("http://dbpedia.org/sparql", queryString);
					 	try {
					 		// Set the DBpedia specific timeout.
					 		((QueryEngineHTTP)qe).addParam("timeout", "10000") ;
					 		com.hp.hpl.jena.query.ResultSet results = qe.execSelect();
					 		String[] schemesDBpedia = {"http","https"};
					 		UrlValidator urlValidatorDBpedia = new UrlValidator(schemesDBpedia);
					 		Resource derivativeClass = model.getResource(matchedDBpediaEntities.get(0).toString());
					 		while (results.hasNext()) {
					 			QuerySolution dbpediaResult = results.next();
					 			RDFNode s = dbpediaResult.get("metaClass");
					 			if(urlValidatorDBpedia.isValid(s.toString()))
					 			{
					 				//This is where the meta graph will be added to the model
					 				//first it is needed to be added to the model or not
					 				//if(!model.containsResource(s))
					 				model.add(derivativeClass,model.getProperty("http://www.w3.org/2000/01/rdf-schema#subClassOf"),s);
					 				derivativeClass = (Resource) s;
					 			}
					 		}
					
					 	}
					 	catch(Exception e)
					 	{
					 		e.printStackTrace();
					 	} 
			 
				 }
				 
				 //CREATE TYPE RESOURCE and ADD IT TO PAGE INDIVIDUAL
				 //if (model.containsResource(ResourceFactory.createResource(FACEBOOKAPI_NS+pageType.getTypeName()))) 
				 //Getting the categories if it exists
				String pageTypeQueryString = "ASK { ?s <"+nameProperty+"> '"+pageType.getTypeName()+"'}";
				AGQuery askSparql = AGQueryFactory.create(pageTypeQueryString);
				QueryExecution pageTypeQE = AGQueryExecutionFactory.create(askSparql, model);
				if(!pageTypeQE.execAsk())
				{
					 //New Page Type Added
					 Resource pageTypeNew = model.createResource(FACEBOOKAPI_NS+pageType.getTypeName());
					//If it is in DAKICK, type is connected.
					//Before adding we need to check for Allegrograph entity exists or not
					 ArrayList<RDFNode> matchedDAKICKEntities4PageType = freeTextMatch(pageType.getTypeName(),model);
					 if(!(matchedDAKICKEntities4PageType == null)&& !matchedDAKICKEntities4PageType.isEmpty())
					 {
							 //We need to add the most relevant entity returned from AllegroGraph
							 //It is not the most relavant, it is the first one only.
							 //for(int j = 0; j < matchedEntities.size();j++)
								 model.add(pageTypeNew, RDF.type, matchedDAKICKEntities4PageType.get(0));
						 
					 }
					 //Search DBpedia
					 ArrayList<RDFNode> matchedDBpediaEntities4PageType = searchDBpedia(pageType.getTypeName(),model);
					 if(!(matchedDBpediaEntities4PageType == null)&& !matchedDBpediaEntities4PageType.isEmpty())
					 {
							//We need to add the most relevant entity returned from AllegroGraph
							//It is not the most relavant, it is the first one only.
						 	model.add(pageTypeNew, RDF.type, matchedDBpediaEntities4PageType.get(0));
					 		//What if we add the first 5 relevant are?
						 	/*for(int j = 0; j < matchedEntities.size();j++)
							 {
								 model.add(pageInd, RDF.type, matchedEntities.get(j));
							 }*/
						 	String queryString = "PREFIX dbo:<http://dbpedia.org/ontology/>" + 
									 "PREFIX : <http://dbpedia.org/resource/>" + 
									 "PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#/>"+  
									 "SELECT ?metaClass WHERE"
									 + "{"
									 +"<"+matchedDBpediaEntities4PageType.get(0)+"> rdfs:subClassOf* ?metaClass."
									 + "}";
						 	QueryExecution qe = new QueryEngineHTTP("http://dbpedia.org/sparql", queryString);
						 	try {
						 		// Set the DBpedia specific timeout.
						 		((QueryEngineHTTP)qe).addParam("timeout", "10000") ;
						 		com.hp.hpl.jena.query.ResultSet results = qe.execSelect();
						 		String[] schemesDBpedia = {"http","https"};
						 		UrlValidator urlValidatorDBpedia = new UrlValidator(schemesDBpedia);
						 		Resource derivativeClass = model.getResource(matchedDBpediaEntities4PageType.get(0).toString());
						 		while (results.hasNext()) {
						 			QuerySolution dbpediaResult = results.next();
						 			RDFNode s = dbpediaResult.get("metaClass");
						 			if(urlValidatorDBpedia.isValid(s.toString()))
						 			{
						 				//This is where the meta graph will be added to the model
						 				//first it is needed to be added to the model or not
						 				//if(!model.containsResource(s))
						 				model.add(derivativeClass,model.getProperty("http://www.w3.org/2000/01/rdf-schema#subClassOf"),s);
						 				derivativeClass = (Resource) s;
						 			}
						 		}
						
						 	}
						 	catch(Exception e)
						 	{
						 		e.printStackTrace();
						 	} 
				 
					 }
					 //Again typename must be pruned.
					 model.add(pageTypeNew,nameProperty, pageType.getTypeName());
					 System.out.println("Page Type "+ pageTypeNew.getURI() +" added.");
					 //Page added
					 model.add(pageInd, RDF.type, pageTypeNew);
					 System.out.println("Page "+ pageInd.getURI() +" added.");
				 }else{
					 //only page added
					 model.add(pageInd, RDF.type, model.getResource(FACEBOOKAPI_NS+pageType.getTypeName()));
					 System.out.println("Page "+ pageName +" added.");
				 }
				 
				 //List Categories and Add them to Allegrograph
				 Iterator<Category> categoryIterator = categoryList.iterator();
				 while(categoryIterator.hasNext())
				 {
					Category newCategory = categoryIterator.next();
					Property hasCategories = model.getProperty(FACEBOOKAPI_NS+"hasCategories");
					 //Getting the categories if it exists
					String categoryQueryString = "ASK {" + 
								"<"+FACEBOOKAPI_NS+newCategory.getId()+"> rdf:type ?o.}";
					AGQuery askSparqlCategoryCheck = AGQueryFactory.create(categoryQueryString);
					QueryExecution categoryQE = AGQueryExecutionFactory.create(askSparqlCategoryCheck, model);
					if(categoryQE.execAsk())
					{
						Resource categoryInd = model.getResource(FACEBOOKAPI_NS+newCategory.getId());
						model.add(pageInd, hasCategories, categoryInd);
					}else{
						 //If it does not exists, creating one and search it in DAKICK & DBPEDIA
						 Resource categoryIndTypeNew = model.createResource(FACEBOOKAPI_NS+newCategory.getId());
						 //Before adding we need to check for Allegrograph entity exists or not
						 ArrayList<RDFNode> matchedDAKICKEntities4Category = freeTextMatch(newCategory.getName(),model);
						 if(!(matchedDAKICKEntities4Category == null)&& !matchedDAKICKEntities4Category.isEmpty())
						 {
							//We need to add the most relevant entity returned from AllegroGraph
							//It is not the most relavant, it is the first one only.
							 model.add(categoryIndTypeNew, RDF.type, matchedDAKICKEntities4Category.get(0));
						 }
						 //If there is no match in Allegrograph?
						 //Search DBpedia
						 ArrayList<RDFNode> matchedDBpediaEntities4Category = searchDBpedia(newCategory.getName(),model);
						 if(!(matchedDBpediaEntities4Category == null)&& !matchedDBpediaEntities4Category.isEmpty())
						 {
								//We need to add the most relevant entity returned from AllegroGraph
								//It is not the most relavant, it is the first one only.
							 	model.add(categoryIndTypeNew, RDF.type, matchedDBpediaEntities4Category.get(0));
						 		//What if we add the first 5 relevant are?
							 	/*for(int j = 0; j < matchedEntities.size();j++)
								 {
									 model.add(pageInd, RDF.type, matchedEntities.get(j));
								 }*/
							 	String queryString = "PREFIX dbo:<http://dbpedia.org/ontology/>" + 
										 "PREFIX : <http://dbpedia.org/resource/>" + 
										 "PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#/>"+  
										 "SELECT ?metaClass WHERE"
										 + "{"
										 		+"<"+matchedDBpediaEntities4Category.get(0)+"> rdfs:subClassOf* ?metaClass."
										 + "}";
							 	QueryExecution qe = new QueryEngineHTTP("http://dbpedia.org/sparql", queryString);
							 	try {
							 		// Set the DBpedia specific timeout.
							 		((QueryEngineHTTP)qe).addParam("timeout", "10000") ;
							 		com.hp.hpl.jena.query.ResultSet results = qe.execSelect();
							 		String[] schemesDBpedia = {"http","https"};
							 		UrlValidator urlValidatorDBpedia = new UrlValidator(schemesDBpedia);
							 		Resource derivativeClass = model.getResource(matchedDBpediaEntities4Category.get(0).toString());
							 		while (results.hasNext()) {
							 			QuerySolution dbpediaResult = results.next();
							 			RDFNode s = dbpediaResult.get("metaClass");
							 			if(urlValidatorDBpedia.isValid(s.toString()))
							 			{
							 				//This is where the meta graph will be added to the model
							 				//first it is needed to be added to the model or not
							 				//if(!model.containsResource(s))
							 				model.add(derivativeClass,model.getProperty("http://www.w3.org/2000/01/rdf-schema#subClassOf"),s);
							 				derivativeClass = (Resource) s;
							 			}
							 		}
							
							 	}
							 	catch(Exception e)
							 	{
							 		e.printStackTrace();
							 	} 
						 }
						 
						 //Again category typename must be pruned.
						 model.add(categoryIndTypeNew,nameProperty, newCategory.getName());
						 System.out.println("Category Type "+ categoryIndTypeNew.getURI() +" added.");
						 //Category added
						 model.add(pageInd, hasCategories, categoryIndTypeNew);
						 System.out.println("Page "+ pageInd.getURI() +" added.");
					 }
				 }
			}
		} catch (SQLException e) {
			
			e.printStackTrace();
		}
	}
	public void convertPreferenceswithDBpediaWithMetaClassesExpanded() throws MalformedURLException
	{
		Statement st;
		try {
			st = db.getCon().createStatement();
			ResultSet result = st.executeQuery("SELECT * FROM page");
			model = connectAGraph();
			while(result.next())
			{
				 
				 //Creating the page from DB 
				 String pageID = result.getString("page_id");
				 String about = result.getString("about");
				 String pageName = result.getString("name");
				 String categories = result.getString("categories");
				 String description = result.getString("description");
				 String page_urlString = result.getString("page_url");
				 String type = result.getString("type");
				 PageTypeImp pageType = new PageTypeImp();
				 pageType.setTypeName(type);
				 pageType.getInfo();
				 
				 //CONVERT CATEGORY LIST TO INDIVIDUALS
				 ArrayList <Category> categoryList = new ArrayList<Category>();
				 String [] categoriesSplit = categories.split("\\W");
				 for(int j = 0; j < categoriesSplit.length;j++)
				 {
					 if(categoriesSplit[j].equals("id") || categoriesSplit[j] == " id" || categoriesSplit[j] == "id")
					 {
							String categoryName = "";
							for(int l = j+4; l < categoriesSplit.length && categoriesSplit[l]!=" " && !categoriesSplit[l].isEmpty() && categoriesSplit[l]!= null ; l++)
									categoryName += categoriesSplit[l]+" ";
							if(j + 4 > categoriesSplit.length)
								System.out.println("This is where index is out of bounds");
							Category newCategory = new Category(categoriesSplit[j+1], categoryName);
							if(!categoryList.contains(newCategory))
								categoryList.add(newCategory);
					}
				 }
				
				 //Creating Ontology Structures
				 //CREATE PAGE RESOURCE
				 Resource pageInd = model.createResource(FACEBOOKAPI_NS+pageID);
				 //Page is added without any Page information about Facebook Page.
				 model.add(pageInd, RDF.type,model.getResource(FACEBOOKAPI_NS+"Page"));
				 System.out.println("Page "+ pageInd.getURI() +" created.");
				 if(pageID.contains("0 /*REDACTED_ID*/") || pageID == "0 /*REDACTED_ID*/")
				 {
					 System.out.print("This is where it blows");
				 }
				 	
				 //Add Description
				 Property descriptionAnnotation = model.getProperty("http://purl.org/dc/elements/1.1/description");
				 //We need to trim the description due to length
				 if(description.length() > 100)
				 {
					 description = description.substring(0,100);
					 //How description will be ended?
				 }
				 model.add(pageInd, descriptionAnnotation, description);
				 
				 //Add about
				 Property aboutAnnotation = model.getProperty(RDFS+"comment");
				 model.add(pageInd,aboutAnnotation,about);
				 
				 //Add name to page
				 //There needs to be page name must be checked in order to remove blanks and other pruning
				 Property nameProperty = model.getProperty(DAKICK_NS+"name");
				 model.add(pageInd, nameProperty, pageName);
				 
				 //Add pageurl
				 Property pageURLProperty = model.getProperty(FACEBOOKAPI_NS+"page_url");
				 model.add(pageInd, pageURLProperty, page_urlString);
				 
				 //Search DAKICK & DBPEDIA for Page Individual Type
				 ArrayList<RDFNode> matchedDAKICKEntities = freeTextMatch(pageName,model);
				 if(!(matchedDAKICKEntities == null)&& !matchedDAKICKEntities.isEmpty())
				 {
						 //We need to add the most relevant entity returned from AllegroGraph
						 //It is not the most relavant, it is the first one only.
						 //for(int j = 0; j < matchedEntities.size();j++)
							 model.add(pageInd, RDF.type, matchedDAKICKEntities.get(0));
					 
				 }
				 //Search DBpedia
				 ArrayList<RDFNode> matchedDBpediaEntities = searchDBpedia(pageName,model);
				 if(!(matchedDBpediaEntities == null)&& !matchedDBpediaEntities.isEmpty())
				 {
						//We need to add the most relevant entity returned from AllegroGraph
						//It is not the most relavant, it is the first one only.
					 	model.add(pageInd, RDF.type, matchedDBpediaEntities.get(0));
				 		//What if we add the first 5 relevant are?
					 	/*for(int j = 0; j < matchedEntities.size();j++)
						 {
							 model.add(pageInd, RDF.type, matchedEntities.get(j));
						 }*/
					 	String queryString = "PREFIX dbo:<http://dbpedia.org/ontology/>" + 
								 "PREFIX : <http://dbpedia.org/resource/>" + 
								 "PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#/>"+  
								 "SELECT ?s1 ?p ?o WHERE"
								 + "{"
								 	+ "{"
								 			+"<"+matchedDBpediaEntities.get(0)+"> (<http://www.w3.org/2000/01/rdf-schema#subClassOf>|<http://www.w3.org/1999/02/22-rdf-syntax-ns#>)* ?o.\r\n" + 
							 				"?s1 ?p ?o. \r\n" + 
							 				"FILTER NOT EXISTS{?s1 rdf:type ?o.}\r\n" + 
						 				"}\r\n" + 
						 				"UNION\r\n" + 
						 				"{\r\n" + 
							 				"<"+matchedDBpediaEntities.get(0)+"> (<http://www.w3.org/2000/01/rdf-schema#subClassOf>|<http://www.w3.org/1999/02/22-rdf-syntax-ns#>) ?o.\r\n" + 
							 				"?o ?p ?s1. \r\n" + 
						 				"}"
								 + "}";
					 	QueryExecution qe = new QueryEngineHTTP("http://dbpedia.org/sparql", queryString);
					 	try {
					 		// Set the DBpedia specific timeout.
					 		((QueryEngineHTTP)qe).addParam("timeout", "10000") ;
					 		com.hp.hpl.jena.query.ResultSet results = qe.execSelect();
					 		String[] schemesDBpedia = {"http","https"};
					 		UrlValidator urlValidatorDBpedia = new UrlValidator(schemesDBpedia);
					 		while (results.hasNext()) {
					 			QuerySolution dbpediaResult = results.next();
					 			RDFNode s = dbpediaResult.get("s1");
					 			RDFNode p = dbpediaResult.get("p");
					 			RDFNode o = dbpediaResult.get("o");
					 			if(urlValidatorDBpedia.isValid(s.toString()))
					 			{
					 				//This is where the meta graph will be added to the model
					 				//first it is needed to be added to the model or not
					 				//if(model.containsResource(s))
					 				model.add((Resource) s,model.getProperty(p.toString()),o);	
					 				//derivativeClass = (Resource) s;
					 			}
					 		}
					
					 	}
					 	catch(Exception e)
					 	{
					 		e.printStackTrace();
					 	} 
				 }
				 //CREATE TYPE RESOURCE and ADD IT TO PAGE INDIVIDUAL
				 //if (model.containsResource(ResourceFactory.createResource(FACEBOOKAPI_NS+pageType.getTypeName()))) 
				 //Getting the categories if it exists
				String pageTypeQueryString = "ASK { ?s <"+nameProperty+"> '"+pageType.getTypeName()+"'}";
				AGQuery askSparql = AGQueryFactory.create(pageTypeQueryString);
				QueryExecution pageTypeQE = AGQueryExecutionFactory.create(askSparql, model);
				if(!pageTypeQE.execAsk())
				{
					 //New Page Type Added
					 Resource pageTypeNew = model.createResource(FACEBOOKAPI_NS+pageType.getTypeName());
					//If it is in DAKICK, type is connected.
					//Before adding we need to check for Allegrograph entity exists or not
					 ArrayList<RDFNode> matchedDAKICKEntities4PageType = freeTextMatch(pageType.getTypeName(),model);
					 if(!(matchedDAKICKEntities4PageType == null)&& !matchedDAKICKEntities4PageType.isEmpty())
					 {
							 //We need to add the most relevant entity returned from AllegroGraph
							 //It is not the most relavant, it is the first one only.
							 //for(int j = 0; j < matchedEntities.size();j++)
								 model.add(pageTypeNew, RDF.type, matchedDAKICKEntities4PageType.get(0));
						 
					 }
					 //Search DBpedia
					 ArrayList<RDFNode> matchedDBpediaEntities4PageType = searchDBpedia(pageType.getTypeName(),model);
					 if(!(matchedDBpediaEntities4PageType == null)&& !matchedDBpediaEntities4PageType.isEmpty())
					 {
						//We need to add the most relevant entity returned from AllegroGraph
						//It is not the most relavant, it is the first one only.
					 	model.add(pageTypeNew, RDF.type, matchedDBpediaEntities4PageType.get(0));
				 		//What if we add the first 5 relevant are?
					 	/*for(int j = 0; j < matchedEntities.size();j++)
						 {
							 model.add(pageInd, RDF.type, matchedEntities.get(j));
						 }*/
					 	String queryString = "PREFIX dbo:<http://dbpedia.org/ontology/>" + 
								 "PREFIX : <http://dbpedia.org/resource/>" + 
								 "PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#/>"+  
								 "SELECT ?s1 ?p ?o WHERE"
								 + "{"
								 	+ "{"
								 		+"<"+matchedDBpediaEntities4PageType.get(0)+"> (<http://www.w3.org/2000/01/rdf-schema#subClassOf>|<http://www.w3.org/1999/02/22-rdf-syntax-ns#>)* ?o.\r\n" + 
								 				"?s1 ?p ?o. \r\n" + 
								 				"FILTER NOT EXISTS{?s1 rdf:type ?o.}\r\n" + 
								 				"}\r\n" + 
								 				"UNION\r\n" + 
								 				"{\r\n" + 
								 				"<"+matchedDBpediaEntities4PageType.get(0)+"> (<http://www.w3.org/2000/01/rdf-schema#subClassOf>|<http://www.w3.org/1999/02/22-rdf-syntax-ns#>) ?o.\r\n" + 
								 				"?o ?p ?s1. \r\n" + 
								 				"}"
								 + "}";
					 	QueryExecution qe = new QueryEngineHTTP("http://dbpedia.org/sparql", queryString);
					 	try {
					 		// Set the DBpedia specific timeout.
					 		((QueryEngineHTTP)qe).addParam("timeout", "10000") ;
					 		com.hp.hpl.jena.query.ResultSet results = qe.execSelect();
					 		String[] schemesDBpedia = {"http","https"};
					 		UrlValidator urlValidatorDBpedia = new UrlValidator(schemesDBpedia);
					 		while (results.hasNext()) {
					 			QuerySolution dbpediaResult = results.next();
					 			RDFNode s = dbpediaResult.get("s1");
					 			RDFNode p = dbpediaResult.get("p");
					 			RDFNode o = dbpediaResult.get("o");
					 			if(urlValidatorDBpedia.isValid(s.toString()))
					 			{
					 				//This is where the meta graph will be added to the model
					 				//first it is needed to be added to the model or not
					 				//if(model.containsResource(s))
					 				model.add((Resource) s,model.getProperty(p.toString()),o);	
					 				//derivativeClass = (Resource) s;
					 			}
					 		}
						
					 	}
					 	catch(Exception e)
					 	{
					 		e.printStackTrace();
					 	} 
					 }
					 //Again typename must be pruned.
					 model.add(pageTypeNew,nameProperty, pageType.getTypeName());
					 System.out.println("Page Type "+ pageTypeNew.getURI() +" added.");
					 //Page added
					 model.add(pageInd, RDF.type, pageTypeNew);
					 System.out.println("Page "+ pageInd.getURI() +" added.");
				 }else{
					 //only page added
					 model.add(pageInd, RDF.type, model.getResource(FACEBOOKAPI_NS+pageType.getTypeName()));
					 System.out.println("Page "+ pageName +" added.");
				 }
				 
				 //List Categories and Add them to Allegrograph
				 Iterator<Category> categoryIterator = categoryList.iterator();
				 while(categoryIterator.hasNext())
				 {
					Category newCategory = categoryIterator.next();
					Property hasCategories = model.getProperty(FACEBOOKAPI_NS+"hasCategories");
					 //Getting the categories if it exists
					String categoryQueryString = "ASK {" + 
								"<"+FACEBOOKAPI_NS+newCategory.getId()+"> rdf:type ?o.}";
					AGQuery askSparqlCategoryCheck = AGQueryFactory.create(categoryQueryString);
					QueryExecution categoryQE = AGQueryExecutionFactory.create(askSparqlCategoryCheck, model);
					if(categoryQE.execAsk())
					{
						Resource categoryInd = model.getResource(FACEBOOKAPI_NS+newCategory.getId());
						model.add(pageInd, hasCategories, categoryInd);
					}else{
						 //If it does not exists, creating one and search it in DAKICK & DBPEDIA
						 Resource categoryIndTypeNew = model.createResource(FACEBOOKAPI_NS+newCategory.getId());
						 //Before adding we need to check for Allegrograph entity exists or not
						 ArrayList<RDFNode> matchedDAKICKEntities4Category = freeTextMatch(newCategory.getName(),model);
						 if(!(matchedDAKICKEntities4Category == null)&& !matchedDAKICKEntities4Category.isEmpty())
						 {
							//We need to add the most relevant entity returned from AllegroGraph
							//It is not the most relavant, it is the first one only.
							 model.add(categoryIndTypeNew, RDF.type, matchedDAKICKEntities4Category.get(0));
						 }
						 //If there is no match in Allegrograph?
						 //Search DBpedia
						 ArrayList<RDFNode> matchedDBpediaEntities4Category = searchDBpedia(newCategory.getName(),model);
						 if(!(matchedDBpediaEntities4Category == null)&& !matchedDBpediaEntities4Category.isEmpty())
						 {
							//We need to add the most relevant entity returned from AllegroGraph
							//It is not the most relavant, it is the first one only.
						 	model.add(categoryIndTypeNew, RDF.type, matchedDBpediaEntities4Category.get(0));
					 		//What if we add the first 5 relevant are?
						 	/*for(int j = 0; j < matchedEntities.size();j++)
							 {
								 model.add(pageInd, RDF.type, matchedEntities.get(j));
							 }*/
						 	String queryString = "PREFIX dbo:<http://dbpedia.org/ontology/>" + 
									 "PREFIX : <http://dbpedia.org/resource/>" + 
									 "PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#/>"+  
									 "SELECT ?s1 ?p ?o WHERE"
									 + "{"
									 	+ "{"
									 		+"<"+matchedDBpediaEntities4Category.get(0)+"> (<http://www.w3.org/2000/01/rdf-schema#subClassOf>|<http://www.w3.org/1999/02/22-rdf-syntax-ns#>)* ?o.\r\n" + 
									 				"?s1 ?p ?o. \r\n" + 
									 				"FILTER NOT EXISTS{?s1 rdf:type ?o.}\r\n" + 
									 				"}\r\n" + 
									 				"UNION\r\n" + 
									 				"{\r\n" + 
									 				"<"+matchedDBpediaEntities4Category.get(0)+"> (<http://www.w3.org/2000/01/rdf-schema#subClassOf>|<http://www.w3.org/1999/02/22-rdf-syntax-ns#>) ?o.\r\n" + 
									 				"?o ?p ?s1. \r\n" + 
									 				"}"
									 + "}";
						 	QueryExecution qe = new QueryEngineHTTP("http://dbpedia.org/sparql", queryString);
						 	try {
						 		// Set the DBpedia specific timeout.
						 		((QueryEngineHTTP)qe).addParam("timeout", "10000") ;
						 		com.hp.hpl.jena.query.ResultSet results = qe.execSelect();
						 		String[] schemesDBpedia = {"http","https"};
						 		UrlValidator urlValidatorDBpedia = new UrlValidator(schemesDBpedia);
						 		while (results.hasNext()) {
						 			QuerySolution dbpediaResult = results.next();
						 			RDFNode s = dbpediaResult.get("s1");
						 			RDFNode p = dbpediaResult.get("p");
						 			RDFNode o = dbpediaResult.get("o");
						 			if(urlValidatorDBpedia.isValid(s.toString()))
						 			{
						 				//This is where the meta graph will be added to the model
						 				//first it is needed to be added to the model or not
						 				//if(model.containsResource(s))
						 				model.add((Resource) s,model.getProperty(p.toString()),o);	
						 				//derivativeClass = (Resource) s;
						 			}
						 		}
						 	}
						 	catch(Exception e)
						 	{
						 		e.printStackTrace();
						 	} 
						 }
						 
						 //Again category typename must be pruned.
						 model.add(categoryIndTypeNew,nameProperty, newCategory.getName());
						 System.out.println("Category Type "+ categoryIndTypeNew.getURI() +" added.");
						 //Category added
						 model.add(pageInd, hasCategories, categoryIndTypeNew);
						 System.out.println("Page "+ pageInd.getURI() +" added.");
					 }
				 }
			}
		} catch (SQLException e) {
			
			e.printStackTrace();
		}
	}
	
	public void convertPagesNoSemantification() throws MalformedURLException
	{
		Statement st;
		try {
			st = db.getCon().createStatement();
			ResultSet result = st.executeQuery("SELECT * FROM page");
			model = connectAGraph();
			while(result.next())
			{
				 
				 //Creating the page from DB 
				 String pageID = result.getString("page_id");
				 String about = result.getString("about");
				 String pageName = result.getString("name");
				 String categories = result.getString("categories");
				 String description = result.getString("description");
				 String page_urlString = result.getString("page_url");
				 String type = result.getString("type");
				 PageTypeImp pageType = new PageTypeImp();
				 pageType.setTypeName(type);
				 pageType.getInfo();
				 
				 //CONVERT CATEGORY LIST TO INDIVIDUALS
				 ArrayList <Category> categoryList = new ArrayList<Category>();
				 String [] categoriesSplit = categories.split("\\W");
				 for(int j = 0; j < categoriesSplit.length;j++)
				 {
					 if(categoriesSplit[j].equals("id") || categoriesSplit[j] == " id" || categoriesSplit[j] == "id")
					 {
							String categoryName = "";
							for(int l = j+4; l < categoriesSplit.length && categoriesSplit[l]!=" " && !categoriesSplit[l].isEmpty() && categoriesSplit[l]!= null ; l++)
									categoryName += categoriesSplit[l]+" ";
							if(j + 4 > categoriesSplit.length)
								System.out.println("This is where index is out of bounds");
							Category newCategory = new Category(categoriesSplit[j+1], categoryName);
							if(!categoryList.contains(newCategory))
								categoryList.add(newCategory);
					}
				 }
				
				 //Creating Ontology Structures
				 //CREATE PAGE RESOURCE
				 Resource pageInd = model.createResource("http://semantic.ege.edu.tr/Ontology/facebookgraphapi#"+pageID);
				 model.add(pageInd, RDF.type,model.getResource(FACEBOOKAPI_NS+"Page"));
				 System.out.println("Page "+ pageInd.getURI() +" created.");
				 if(pageID.contains("0 /*REDACTED_ID*/") || pageID == "0 /*REDACTED_ID*/")
				 {
					 System.out.print("This is where it blows");
				 }
				 
				 //Add Description
				 Property descriptionAnnotation = model.getProperty("http://purl.org/dc/elements/1.1/description");
				 //We need to trim the description due to length
				 if(description.length() > 100)
				 {
					 description = description.substring(0,100);
					 //How description will be ended?
				 }
				 model.add(pageInd, descriptionAnnotation, description);
				 
				 //Add about
				 Property aboutAnnotation = model.getProperty(RDFS+"comment");
				 model.add(pageInd,aboutAnnotation,about);
				 
				 //Add name to page
				 //There needs to be page name must be checked in order to remove blanks and other pruning
				 Property nameProperty = model.getProperty(DAKICK_NS+"name");
				 model.add(pageInd, nameProperty, pageName);
				 
				 //Add pageurl
				 Property pageURLProperty = model.getProperty(FACEBOOKAPI_NS+"page_url");
				 model.add(pageInd, pageURLProperty, page_urlString);
				 
				 //CREATE TYPE RESOURCE and ADD IT TO PAGE INDIVIDUAL
				 Resource page_typeInd = model.getResource(FACEBOOKAPI_NS+pageType.getTypeName());
				 if((page_typeInd == null) || (page_typeInd.equals(null)))
				 {
					 //New Page Type Added
					 Resource page_typeNew = model.createResource(FACEBOOKAPI_NS+pageType.getTypeName());
					 //If it is in DAKICK, type is connected.
					 model.add(page_typeNew,nameProperty, pageType.getTypeName());
					 System.out.println("Page Type "+ page_typeNew.getURI() +" added.");
					 //Page added
					 model.add(pageInd, RDF.type, page_typeNew);
					 System.out.println("Page "+ pageInd.getURI() +" added.");
				 }
				 
				 //List Categories and Add them to Allegrograph
				 Iterator<Category> categoryIterator = categoryList.iterator();
				 while(categoryIterator.hasNext())
				 {
					 Category newCategory = categoryIterator.next();
					 Property hasCategories = model.getProperty(FACEBOOKAPI_NS+"hasCategories");
					 //Getting the categories if it exists
					 Resource page_type = model.getResource(FACEBOOKAPI_NS+newCategory.getId());
					 if(page_type != null)
					 {
						 model.add(pageInd, hasCategories, page_type);
					 }else{
						 //If it does not exists, creating one
						 Resource page_typeNew = model.createResource(FACEBOOKAPI_NS+newCategory.getId());
						 model.add(page_typeNew, RDF.type, model.getResource(FACEBOOKAPI_NS+"page_type"));
						 //Here getName defines resources with blank spaces, 
						 //It needs to be fixed with substring value and more further with sub categories
						 model.add(page_typeNew, model.getProperty(FOAF_NS+"name"), newCategory.getName());
						 model.add(pageInd, hasCategories, page_typeNew);
					 }
				 }
			}
		} catch (SQLException e) {
			
			e.printStackTrace();
		}
	}
	public void convertPreferenceswithDBpediaWithMetaClassesIndividualClassDetection() {
			Statement st;
			try {
				st = db.getCon().createStatement();
				ResultSet result = st.executeQuery("SELECT * FROM page");
				model = connectAGraph();
				while(result.next())
				{
					 
					 //Creating the page from DB 
					 String pageID = result.getString("page_id");
					 String about = result.getString("about");
					 String pageName = result.getString("name");
					 String categories = result.getString("categories");
					 String description = result.getString("description");
					 String page_urlString = result.getString("page_url");
					 String type = result.getString("type");
					 PageTypeImp pageType = new PageTypeImp();
					 pageType.setTypeName(type);
					 pageType.getInfo();
					 
					 //CONVERT CATEGORY LIST TO INDIVIDUALS
					 ArrayList <Category> categoryList = new ArrayList<Category>();
					 String [] categoriesSplit = categories.split("\\W");
					 for(int j = 0; j < categoriesSplit.length;j++)
					 {
						 if(categoriesSplit[j].equals("id") || categoriesSplit[j] == " id" || categoriesSplit[j] == "id")
						 {
								String categoryName = "";
								for(int l = j+4; l < categoriesSplit.length && categoriesSplit[l]!=" " && !categoriesSplit[l].isEmpty() && categoriesSplit[l]!= null ; l++)
										categoryName += categoriesSplit[l]+" ";
								if(j + 4 > categoriesSplit.length)
									System.out.println("This is where index is out of bounds");
								Category newCategory = new Category(categoriesSplit[j+1], categoryName);
								if(!categoryList.contains(newCategory))
									categoryList.add(newCategory);
						}
					 }
					
					 //Creating Ontology Structures
					 //CREATE PAGE RESOURCE
					 //Do not create if there is one.
					 String pageQueryString = "ASK {" + 
								"  <"+FACEBOOKAPI_NS+pageID+"> rdf:type <"+FACEBOOKAPI_NS+"Page>." + 
								"}  ";
					AGQuery askSparql = AGQueryFactory.create(pageQueryString);
					QueryExecution basicSimQE = AGQueryExecutionFactory.create(askSparql, model);
					//Check if there is already a page with that ID
					if(!basicSimQE.execAsk())
					{
						 Resource pageInd = model.createResource(FACEBOOKAPI_NS+pageID);
						 //Page is added without any Page information about Facebook Page.
						 model.add(pageInd, RDF.type,model.getResource(FACEBOOKAPI_NS+"Page"));
						 System.out.println("Page "+ pageInd.getURI() +" created.");
						 if(pageID.contains("0 /*REDACTED_ID*/") || pageID == "0 /*REDACTED_ID*/")
						 {
							 System.out.print("This is where it blows");
						 }
						 	
						 //Add Description
						 Property descriptionAnnotation = model.getProperty("http://purl.org/dc/elements/1.1/description");
						 //We need to trim the description due to length
						 if(description.length() > 100)
						 {
							 description = description.substring(0,100);
							 //How description will be ended?
						 }
						 model.add(pageInd, descriptionAnnotation, description);
						 
						 //Add about
						 Property aboutAnnotation = model.getProperty(RDFS+"comment");
						 model.add(pageInd,aboutAnnotation,about);
						 
						 //Add name to page
						 //There needs to be page name must be checked in order to remove blanks and other pruning
						 Property nameProperty = model.getProperty(DAKICK_NS+"name");
						 model.add(pageInd, nameProperty, pageName);
						 
						 //Add pageurl
						 Property pageURLProperty = model.getProperty(FACEBOOKAPI_NS+"page_url");
						 model.add(pageInd, pageURLProperty, page_urlString);
						 
						 //Search DAKICK & DBPEDIA for Page Individual Type
						 ArrayList<RDFNode> matchedDAKICKEntities = freeTextMatch(pageName,model);
						 if(!(matchedDAKICKEntities == null)&& !matchedDAKICKEntities.isEmpty())
						 {
								 //We need to add the most relevant entity returned from AllegroGraph
								 //It is not the most relavant, it is the first one only.
								 //for(int j = 0; j < matchedEntities.size();j++)
									 model.add(pageInd, RDF.type, matchedDAKICKEntities.get(0));
							 
						 }
						 //Search DBpedia
						 ArrayList<RDFNode> matchedDBpediaEntities = searchDBpediaABOXTBOXSeperated(pageName);
						 if(!(matchedDBpediaEntities == null)&& !matchedDBpediaEntities.isEmpty())
						 {
								//We need to add the most relevant entity returned from AllegroGraph
								//It is not the most relavant, it is the first one only.
							 	model.add(pageInd, RDF.type, matchedDBpediaEntities.get(0));
						 		//What if we add the first 5 relevant are?
							 	/*for(int j = 0; j < matchedEntities.size();j++)
								 {
									 model.add(pageInd, RDF.type, matchedEntities.get(j));
								 }*/
	//						 	String queryString = "PREFIX dbo:<http://dbpedia.org/ontology/>" + 
	//									 "PREFIX : <http://dbpedia.org/resource/>" + 
	//									 "PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#/>"+  
	//									 "SELECT ?s1 ?p ?o WHERE"
	//									 + "{"
	//									 	+ "{"
	//									 			+"<"+matchedDBpediaEntities.get(0)+"> (<http://www.w3.org/2000/01/rdf-schema#subClassOf>|<http://www.w3.org/1999/02/22-rdf-syntax-ns#>)* ?o.\r\n" + 
	//								 				"?s1 ?p ?o. \r\n" + 
	//								 				"FILTER NOT EXISTS{?s1 rdf:type ?o.}\r\n" + 
	//							 				"}\r\n" + 
	//							 				"UNION\r\n" + 
	//							 				"{\r\n" + 
	//								 				"<"+matchedDBpediaEntities.get(0)+"> (<http://www.w3.org/2000/01/rdf-schema#subClassOf>|<http://www.w3.org/1999/02/22-rdf-syntax-ns#>) ?o.\r\n" + 
	//								 				"?o ?p ?s1. \r\n" + 
	//							 				"}"
	//									 + "}";
							 	String queryString = "PREFIX dbo:<http://dbpedia.org/ontology/>" + 
										 "PREFIX : <http://dbpedia.org/resource/>" + 
										 "PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#/>"+  
										 "SELECT ?s1 ?o WHERE"
										 + "{"
										 			+"<"+matchedDBpediaEntities.get(0)+"> (<http://www.w3.org/2000/01/rdf-schema#subClassOf>|<http://www.w3.org/1999/02/22-rdf-syntax-ns#>)* ?o.\r\n"  
									 				+"?s1 <http://www.w3.org/2000/01/rdf-schema#subClassOf> ?o. \r\n"  
										 + "}";
							 	QueryExecution qe = new QueryEngineHTTP("http://dbpedia.org/sparql", queryString);
							 	try {
							 		// Set the DBpedia specific timeout.
							 		((QueryEngineHTTP)qe).addParam("timeout", "10000") ;
							 		com.hp.hpl.jena.query.ResultSet results = qe.execSelect();
							 		String[] schemesDBpedia = {"http","https"};
							 		UrlValidator urlValidatorDBpedia = new UrlValidator(schemesDBpedia);
							 		while (results.hasNext()) {
							 			QuerySolution dbpediaResult = results.next();
							 			RDFNode s = dbpediaResult.get("s1");
							 			RDFNode p = dbpediaResult.get("p");
							 			RDFNode o = dbpediaResult.get("o");
							 			if(urlValidatorDBpedia.isValid(s.toString()))
							 			{
							 				//This is where the meta graph will be added to the model
							 				//first it is needed to be added to the model or not
							 				//if(model.containsResource(s))
							 				model.add((Resource) s,model.getProperty(p.toString()),o);	
							 				System.out.println("DBpedia triple "+s.toString()+" "+p.toString()+" "+o.toString()+" based on page name is added.");
							 				//derivativeClass = (Resource) s;
							 				
							 			}
							 		}
							
							 	}
							 	catch(Exception e)
							 	{
							 		e.printStackTrace();
							 	} 
						 }
					
						 //CREATE TYPE RESOURCE and ADD IT TO PAGE INDIVIDUAL
						 //if (model.containsResource(ResourceFactory.createResource(FACEBOOKAPI_NS+pageType.getTypeName()))) 
						 //Getting the categories if it exists
						String pageTypeQueryString = "ASK { ?s <"+nameProperty+"> '"+pageType.getTypeName()+"'}";
						AGQuery askSparqlType = AGQueryFactory.create(pageTypeQueryString);
						QueryExecution pageTypeQE = AGQueryExecutionFactory.create(askSparqlType, model);
						if(!pageTypeQE.execAsk())
						{
							 //New Page Type Added
							 Resource pageTypeNew = model.createResource(FACEBOOKAPI_NS+pageType.getTypeName());
							//If it is in DAKICK, type is connected.
							//Before adding we need to check for Allegrograph entity exists or not
							 ArrayList<RDFNode> matchedDAKICKEntities4PageType = freeTextMatch(pageType.getTypeName(),model);
							 if(!(matchedDAKICKEntities4PageType == null)&& !matchedDAKICKEntities4PageType.isEmpty())
							 {
									 //We need to add the most relevant entity returned from AllegroGraph
									 //It is not the most relavant, it is the first one only.
									 //for(int j = 0; j < matchedEntities.size();j++)
										 model.add(pageTypeNew, RDF.type, matchedDAKICKEntities4PageType.get(0));
								 
							 }
							 //Search DBpedia
							 ArrayList<RDFNode> matchedDBpediaEntities4PageType = searchDBpediaABOXTBOXSeperated(pageType.getTypeName());
							 if(!(matchedDBpediaEntities4PageType == null)&& !matchedDBpediaEntities4PageType.isEmpty())
							 {
								//We need to add the most relevant entity returned from AllegroGraph
								//It is not the most relavant, it is the first one only.
							 	model.add(pageTypeNew, RDF.type, matchedDBpediaEntities4PageType.get(0));
						 		//What if we add the first 5 relevant are?
							 	/*for(int j = 0; j < matchedEntities.size();j++)
								 {
									 model.add(pageInd, RDF.type, matchedEntities.get(j));
								 }*/
	//						 	String queryString = "PREFIX dbo:<http://dbpedia.org/ontology/>" + 
	//									 "PREFIX : <http://dbpedia.org/resource/>" + 
	//									 "PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#/>"+  
	//									 "SELECT ?s1 ?p ?o WHERE"
	//									 + "{"
	//									 	+ "{"
	//									 		+"<"+matchedDBpediaEntities4PageType.get(0)+"> (<http://www.w3.org/2000/01/rdf-schema#subClassOf>|<http://www.w3.org/1999/02/22-rdf-syntax-ns#>)* ?o.\r\n" + 
	//									 				"?s1 ?p ?o. \r\n" + 
	//									 				"FILTER NOT EXISTS{?s1 rdf:type ?o.}\r\n" + 
	//									 				"}\r\n" + 
	//									 				"UNION\r\n" + 
	//									 				"{\r\n" + 
	//									 				"<"+matchedDBpediaEntities4PageType.get(0)+"> (<http://www.w3.org/2000/01/rdf-schema#subClassOf>|<http://www.w3.org/1999/02/22-rdf-syntax-ns#>) ?o.\r\n" + 
	//									 				"?o ?p ?s1. \r\n" + 
	//									 				"}"
	//									 + "}";
	//						 	QueryExecution qe = new QueryEngineHTTP("http://dbpedia.org/sparql", queryString);
	//						 	try {
	//						 		// Set the DBpedia specific timeout.
	//						 		((QueryEngineHTTP)qe).addParam("timeout", "10000") ;
	//						 		com.hp.hpl.jena.query.ResultSet results = qe.execSelect();
	//						 		String[] schemesDBpedia = {"http","https"};
	//						 		UrlValidator urlValidatorDBpedia = new UrlValidator(schemesDBpedia);
	//						 		Resource derivativeClass = model.getResource(matchedDBpediaEntities4PageType.get(0).toString());
	//						 		while (results.hasNext()) {
	//						 			QuerySolution dbpediaResult = results.next();
	//						 			RDFNode s = dbpediaResult.get("s1");
	//						 			RDFNode p = dbpediaResult.get("p");
	//						 			RDFNode o = dbpediaResult.get("o");
	//						 			if(urlValidatorDBpedia.isValid(s.toString()))
	//						 			{
	//						 				//This is where the meta graph will be added to the model
	//						 				//first it is needed to be added to the model or not
	//						 				//if(model.containsResource(s))
	//						 				model.add((Resource) s,model.getProperty(p.toString()),o);	
	//						 				//derivativeClass = (Resource) s;
	//						 				System.out.println("DBpedia triple "+s.toString()+" "+p.toString()+" "+o.toString()+" based on type is added.");
	//						 			}
	//						 		}
	//							
	//						 	}
	//						 	catch(Exception e)
	//						 	{
	//						 		e.printStackTrace();
	//						 	} 
							 }
							 //Again typename must be pruned.
							 model.add(pageTypeNew,nameProperty, pageType.getTypeName());
							 System.out.println("Page Type "+ pageTypeNew.getURI() +" added.");
							 //Page added
							 model.add(pageInd, RDF.type, pageTypeNew);
							 System.out.println("Page "+ pageInd.getURI() +" added.");
						 }else{
							 //only page added
							 model.add(pageInd, RDF.type, model.getResource(FACEBOOKAPI_NS+pageType.getTypeName()));
							 System.out.println("Only Page "+ pageName +" added.");
						 }
						 
							 //List Categories and Add them to Allegrograph
							 Iterator<Category> categoryIterator = categoryList.iterator();
							 while(categoryIterator.hasNext())
							 {
								Category newCategory = categoryIterator.next();
								Property hasCategories = model.getProperty(FACEBOOKAPI_NS+"hasCategories");
								 //Getting the categories if it exists
								String categoryQueryString = "ASK {" + 
											"<"+FACEBOOKAPI_NS+newCategory.getId()+"> rdf:type ?o.}";
								AGQuery askSparqlCategoryCheck = AGQueryFactory.create(categoryQueryString);
								QueryExecution categoryQE = AGQueryExecutionFactory.create(askSparqlCategoryCheck, model);
								if(categoryQE.execAsk())
								{
									Resource categoryInd = model.getResource(FACEBOOKAPI_NS+newCategory.getId());
									model.add(pageInd, hasCategories, categoryInd);
								}else{
									 //If it does not exists, creating one and search it in DAKICK & DBPEDIA
									 Resource categoryIndTypeNew = model.createResource(FACEBOOKAPI_NS+newCategory.getId());
									 //Before adding we need to check for Allegrograph entity exists or not
									 ArrayList<RDFNode> matchedDAKICKEntities4Category = freeTextMatch(newCategory.getName(),model);
									 if(!(matchedDAKICKEntities4Category == null)&& !matchedDAKICKEntities4Category.isEmpty())
									 {
										//We need to add the most relevant entity returned from AllegroGraph
										//It is not the most relavant, it is the first one only.
										 model.add(categoryIndTypeNew, RDF.type, matchedDAKICKEntities4Category.get(0));
									 }
									 //If there is no match in Allegrograph?
									 //Search DBpedia
									 ArrayList<RDFNode> matchedDBpediaEntities4Category = searchDBpediaABOXTBOXSeperated(newCategory.getName());
									 if(!(matchedDBpediaEntities4Category == null)&& !matchedDBpediaEntities4Category.isEmpty())
									 {
										//We need to add the most relevant entity returned from AllegroGraph
										//It is not the most relavant, it is the first one only.
									 	model.add(categoryIndTypeNew, RDF.type, matchedDBpediaEntities4Category.get(0));
								 		//What if we add the first 5 relevant are?
									 	/*for(int j = 0; j < matchedEntities.size();j++)
										 {
											 model.add(pageInd, RDF.type, matchedEntities.get(j));
										 }*/
	//								 	String queryString = "PREFIX dbo:<http://dbpedia.org/ontology/>" + 
	//											 "PREFIX : <http://dbpedia.org/resource/>" + 
	//											 "PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#/>"+  
	//											 "SELECT ?s1 ?p ?o WHERE"
	//											 + "{"
	//											 	+ "{"
	//											 		+"<"+matchedDBpediaEntities4Category.get(0)+"> (<http://www.w3.org/2000/01/rdf-schema#subClassOf>|<http://www.w3.org/1999/02/22-rdf-syntax-ns#>)* ?o.\r\n" + 
	//											 				"?s1 ?p ?o. \r\n" + 
	//											 				"FILTER NOT EXISTS{?s1 rdf:type ?o.}\r\n" + 
	//											 				"}\r\n" + 
	//											 				"UNION\r\n" + 
	//											 				"{\r\n" + 
	//											 				"<"+matchedDBpediaEntities4Category.get(0)+"> (<http://www.w3.org/2000/01/rdf-schema#subClassOf>|<http://www.w3.org/1999/02/22-rdf-syntax-ns#>) ?o.\r\n" + 
	//											 				"?o ?p ?s1. \r\n" + 
	//											 				"}"
	//											 + "}";
	//								 	QueryExecution qe = new QueryEngineHTTP("http://dbpedia.org/sparql", queryString);
	//								 	try {
	//								 		// Set the DBpedia specific timeout.
	//								 		((QueryEngineHTTP)qe).addParam("timeout", "10000") ;
	//								 		com.hp.hpl.jena.query.ResultSet results = qe.execSelect();
	//								 		String[] schemesDBpedia = {"http","https"};
	//								 		UrlValidator urlValidatorDBpedia = new UrlValidator(schemesDBpedia);
	//								 		Resource derivativeClass = model.getResource(matchedDBpediaEntities4Category.get(0).toString());
	//								 		while (results.hasNext()) {
	//								 			QuerySolution dbpediaResult = results.next();
	//								 			RDFNode s = dbpediaResult.get("s1");
	//								 			RDFNode p = dbpediaResult.get("p");
	//								 			RDFNode o = dbpediaResult.get("o");
	//								 			if(urlValidatorDBpedia.isValid(s.toString()))
	//								 			{
	//								 				//This is where the meta graph will be added to the model
	//								 				//first it is needed to be added to the model or not
	//								 				//if(model.containsResource(s))
	//								 				model.add((Resource) s,model.getProperty(p.toString()),o);	
	//								 				//derivativeClass = (Resource) s;
	//								 				System.out.println("DBpedia triple "+s.toString()+" "+p.toString()+" "+o.toString()+" based on category is added.");
	//								 			}
	//								 		}
	//								 	}
	//								 	catch(Exception e)
	//								 	{
	//								 		e.printStackTrace();
	//								 	} 
									 }
									 
									 //Again category typename must be pruned.
									 model.add(categoryIndTypeNew,nameProperty, newCategory.getName());
									 System.out.println("Category Type "+ categoryIndTypeNew.getURI() +" added.");
									 //Category added
									 model.add(pageInd, hasCategories, categoryIndTypeNew);
									 System.out.println("Page "+ pageInd.getURI() +" added.");
							 }
						 }
					}
				}
			} catch (SQLException e) {
				
				e.printStackTrace();
			}
		}
	public void convertFOAFwithDBpedia() throws SQLException {
		Statement st = db.getCon().createStatement();
		ResultSet result = st.executeQuery("SELECT * FROM user");
		//ResultSet resultCount = st.executeQuery("SELECT COUNT(*) AS numberCount FROM user");
		//if(resultCount.next())
		//	System.out.println("Total number of users : "+resultCount.getString("numberCount"));
		model = connectAGraph();
		//For each user in user table
		while(result.next())
		{
			 
			 Statement st3 = db.getCon().createStatement();
			 String facebookID = result.getString("uid");
			 String fullName = result.getString("name");
			
			 //Creating ontology structures
			 Resource user = model.createResource("http://semantic.ege.edu.tr/Ontology/socialike.owl/"+facebookID);
			 Property foafFirstName = model.getProperty("http://xmlns.com/foaf/0.1/firstName");
			 Property foafSurname = model.getProperty("http://xmlns.com/foaf/0.1/surName");
			
			 String[] elements = fullName.split(" ");
			 //Checking these lists are null or not
			 if(elements.length > 3)
			 {
				 //If the name is more than 3 words, last word is taken as surname, other words is taken as name
				 String nameText="";
				 for(int i=0; i < elements.length-1; i++)
					 if(elements[i] != null)
						 nameText += elements[i]+" ";
				 if(nameText != "")
				 {
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
				 if(elements[elements.length-1] != null)
				 {
					 String surnameText = elements[elements.length-1];
					 Literal surname = model.createLiteral(surnameText);
					 model.add(user, foafSurname, surname);
				 }
			 }
			 else if(elements.length == 3)
			 {
				 if((elements[0] != null)&&(elements[1]!= null))
				 {
					 String nameText = elements[0]+" "+elements[1];
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
				 else if ((elements[1] == null) && elements[0]!= null)
				 {
					 String nameText = elements[0];
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
				 if(elements[2] != null)
				 {
					 String surnameText = elements[2];
					 Literal surname = model.createLiteral(surnameText);
					 model.add(user, foafSurname, surname);
				 }
				 
			 }else if(elements.length == 2)
			 {
				 if((elements[0] != null))
				 {
					 String nameText = elements[0];
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
				 if(elements[1] != null)
				 {
					 String surnameText = elements[1];
					 Literal surname = model.createLiteral(surnameText);
					 model.add(user, foafSurname, surname);
				 }
			 } else if (elements.length == 1)
			 {
				 if((elements[0] != null))
				 {
					 String nameText = elements[0];
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
			 }
			 //Adding these structures into Person model
			 model.add(user, RDF.type,model.getResource(FOAF_NS+"Person"));
			 
			 Property foafKnows = model.getProperty("http://xmlns.com/foaf/0.1/knows");
			 ResultSet resultFriend = st3.executeQuery("SELECT uid2 FROM friend WHERE uid1 = "+facebookID);
			 //Adding friends of the user into model
			 while(resultFriend.next())
			 {
				 String friendID = resultFriend.getString("uid2");
				 Resource friend = model.createResource("http://semantic.ege.edu.tr/Ontology/socialike.owl/"+friendID);
				 model.add(user,foafKnows,friend);
			 }
			 System.out.println("Person with ID "+facebookID+" is added");
			 
			 
			 String interests = result.getString("interests");
			 if((interests != null)&&(!interests.isEmpty())&&(interests != ""))
			 {
				 String[] interestsArray = interests.split(",");
				 
				 Property topic_interest = model.getProperty("http://xmlns.com/foaf/0.1/topic_interest");
				 
				 for(int i = 0; i < interestsArray.length;i++)
				 {
					 
					 //Before adding we need to check for Allegrograph entity exists or not??
					 ArrayList<RDFNode> matchedEntities = freeTextMatch(interestsArray[i],model);
					 if(!(matchedEntities == null)&& !matchedEntities.isEmpty())
					 {
							 //We need to add the most relevant entity returned from AllegroGraph
							 //It is not the most relavant, it is the first one only.
							 //for(int j = 0; j < matchedEntities.size();j++)
						 	model.add(user, topic_interest, matchedEntities.get(0));
						 	//To catch how this matched entity is added to profile we need to add a new property 
						 	//model.add();
							System.out.println("Person with ID "+facebookID+" has DaKick interests "+matchedEntities.get(0)+" added");
					 }
					 //Search DBpedia
					 ArrayList<RDFNode> matchedDBpediaEntities = searchDBpedia(interestsArray[i],model);
					 String[] schemes = {"http","https"};
					 UrlValidator urlValidator = new UrlValidator(schemes);
					 if(!(matchedDBpediaEntities == null)&& !matchedDBpediaEntities.isEmpty())
					 {
							//We need to add the most relevant entity returned from AllegroGraph
							//It is not the most relavant, it is the first one only.
						
						 	if(urlValidator.isValid(matchedDBpediaEntities.get(0).toString()))
						 	{
						 		try {
						 		model.add(user, topic_interest, matchedDBpediaEntities.get(0));
						 		System.out.println("Person with ID "+facebookID+" has DBpedia interests "+matchedDBpediaEntities.get(0)+" added");
						 		}catch(Exception e)
						 		{
						 			e.printStackTrace();
						 		}
						 	}
					 }
					//What if there is no match of interest in these datasets?	 	
					//model.add(user, topic_interest, interestsArray[i]);
					//System.out.println("Person with ID "+facebookID+" has interests "+interestsArray[i]+" added");
				 }
			 }
		}
	}
	public void convertFOAFwithDBpediaAndMetaClasses() throws SQLException {
		Statement st = db.getCon().createStatement();
		ResultSet result = st.executeQuery("SELECT * FROM user");
		//ResultSet resultCount = st.executeQuery("SELECT COUNT(*) AS numberCount FROM user");
		//if(resultCount.next())
		//	System.out.println("Total number of users : "+resultCount.getString("numberCount"));
		model = connectAGraph();
		//For each user in user table
		while(result.next())
		{
			 
			 Statement st3 = db.getCon().createStatement();
			 String facebookID = result.getString("uid");
			 String fullName = result.getString("name");
			
			 //Creating ontology structures
			 Resource user = model.createResource("http://semantic.ege.edu.tr/Ontology/socialike.owl/"+facebookID);
			 Property foafFirstName = model.getProperty("http://xmlns.com/foaf/0.1/firstName");
			 Property foafSurname = model.getProperty("http://xmlns.com/foaf/0.1/surName");
			
			 String[] elements = fullName.split(" ");
			 //Checking these lists are null or not
			 if(elements.length > 3)
			 {
				 //If the name is more than 3 words, last word is taken as surname, other words is taken as name
				 String nameText="";
				 for(int i=0; i < elements.length-1; i++)
					 if(elements[i] != null)
						 nameText += elements[i]+" ";
				 if(nameText != "")
				 {
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
				 if(elements[elements.length-1] != null)
				 {
					 String surnameText = elements[elements.length-1];
					 Literal surname = model.createLiteral(surnameText);
					 model.add(user, foafSurname, surname);
				 }
			 }
			 else if(elements.length == 3)
			 {
				 if((elements[0] != null)&&(elements[1]!= null))
				 {
					 String nameText = elements[0]+" "+elements[1];
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
				 else if ((elements[1] == null) && elements[0]!= null)
				 {
					 String nameText = elements[0];
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
				 if(elements[2] != null)
				 {
					 String surnameText = elements[2];
					 Literal surname = model.createLiteral(surnameText);
					 model.add(user, foafSurname, surname);
				 }
				 
			 }else if(elements.length == 2)
			 {
				 if((elements[0] != null))
				 {
					 String nameText = elements[0];
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
				 if(elements[1] != null)
				 {
					 String surnameText = elements[1];
					 Literal surname = model.createLiteral(surnameText);
					 model.add(user, foafSurname, surname);
				 }
			 } else if (elements.length == 1)
			 {
				 if((elements[0] != null))
				 {
					 String nameText = elements[0];
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
			 }
			 //Adding these structures into Person model
			 model.add(user, RDF.type,model.getResource(FOAF_NS+"Person"));
			 
			 Property foafKnows = model.getProperty("http://xmlns.com/foaf/0.1/knows");
			 ResultSet resultFriend = st3.executeQuery("SELECT uid2 FROM friend WHERE uid1 = "+facebookID);
			 //Adding friends of the user into model
			 while(resultFriend.next())
			 {
				 String friendID = resultFriend.getString("uid2");
				 Resource friend = model.createResource("http://semantic.ege.edu.tr/Ontology/socialike.owl/"+friendID);
				 model.add(user,foafKnows,friend);
			 }
			 System.out.println("Person with ID "+facebookID+" is added");
			 
			 
			 String interests = result.getString("interests");
			 if((interests != null)&&(!interests.isEmpty())&&(interests != ""))
			 {
				 String[] interestsArray = interests.split(",");
				 
				 Property topic_interest = model.getProperty("http://xmlns.com/foaf/0.1/topic_interest");
				 
				 for(int i = 0; i < interestsArray.length;i++)
				 {
					 
					 //Before adding we need to check for Allegrograph entity exists or not??
					 ArrayList<RDFNode> matchedEntities = freeTextMatch(interestsArray[i],model);
					 if(!(matchedEntities == null)&& !matchedEntities.isEmpty())
					 {
							 //We need to add the most relevant entity returned from AllegroGraph
							 //It is not the most relavant, it is the first one only.
							 //for(int j = 0; j < matchedEntities.size();j++)
						 	model.add(user, topic_interest, matchedEntities.get(0));
						 	
						 	//To catch how this matched entity is added to profile we need to add a new property 
						 	//model.add();
							System.out.println("Person with ID "+facebookID+" has DaKick interests "+matchedEntities.get(0)+" added");
					 }
					 //Search DBpedia
					 ArrayList<RDFNode> matchedDBpediaEntities = searchDBpedia(interestsArray[i],model);
					 String[] schemes = {"http","https"};
					 UrlValidator urlValidator = new UrlValidator(schemes);
					 if(!(matchedDBpediaEntities == null)&& !matchedDBpediaEntities.isEmpty())
					 {
							//We need to add the most relevant entity returned from AllegroGraph
							//It is not the most relavant, it is the first one only.
						
						 	if(urlValidator.isValid(matchedDBpediaEntities.get(0).toString()))
						 	{
						 		try {
						 			model.add(user, topic_interest, matchedDBpediaEntities.get(0));
						 			String queryString = "PREFIX dbo:<http://dbpedia.org/ontology/>" + 
										 "PREFIX : <http://dbpedia.org/resource/>" + 
										 "PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#/>"+  
										 "SELECT ?metaClass WHERE"
										 + "{"
										 		+"<"+matchedDBpediaEntities.get(0)+"> rdfs:subClassOf* ?metaClass."
										 + "}";
								 	QueryExecution qe = new QueryEngineHTTP("http://dbpedia.org/sparql", queryString);
								 	try {
								 		// Set the DBpedia specific timeout.
								 		((QueryEngineHTTP)qe).addParam("timeout", "10000") ;
								 		com.hp.hpl.jena.query.ResultSet results = qe.execSelect();
								 		String[] schemesDBpedia = {"http","https"};
								 		UrlValidator urlValidatorDBpedia = new UrlValidator(schemesDBpedia);
								 		Resource derivativeClass = model.getResource(matchedDBpediaEntities.get(0).toString());
								 		while (results.hasNext()) {
								 			QuerySolution dbpediaResult = results.next();
								 			RDFNode s = dbpediaResult.get("metaClass");
								 			if(urlValidatorDBpedia.isValid(s.toString()))
								 			{
								 				//This is where the meta graph will be added to the model
								 				//first it is needed to be added to the model or not
								 				//if(model.containsResource(s))
								 				model.add(derivativeClass,model.getProperty("http://www.w3.org/2000/01/rdf-schema#subClassOf"),s);
								 					
								 				derivativeClass = (Resource) s;
								 			}
								 		}
							
								 	}
								 	catch(Exception e)
								 	{
								 		e.printStackTrace();
								 	} 
						 			System.out.println("Person with ID "+facebookID+" has DBpedia interests "+matchedDBpediaEntities.get(0)+" added");
						 		}catch(Exception e)
						 		{
						 			e.printStackTrace();
						 		}
						 	}
					 }
					//What if there is no match of interest in these datasets?	 	
					//model.add(user, topic_interest, interestsArray[i]);
					//System.out.println("Person with ID "+facebookID+" has interests "+interestsArray[i]+" added");
				 }
			 }
		}
	}
	public void convertFOAFwithDBpediaAndMetaClassesExpandedIndividualClassDetection() throws SQLException {
		Statement st = db.getCon().createStatement();
		ResultSet result = st.executeQuery("SELECT * FROM user");
		//ResultSet resultCount = st.executeQuery("SELECT COUNT(*) AS numberCount FROM user");
		//if(resultCount.next())
		//	System.out.println("Total number of users : "+resultCount.getString("numberCount"));
		model = connectAGraph();
		//For each user in user table
		while(result.next())
		{
			 
			 Statement st3 = db.getCon().createStatement();
			 String facebookID = result.getString("uid");
			 String fullName = result.getString("name");
			
			 //Creating ontology structures
			 Resource user = model.createResource("http://semantic.ege.edu.tr/Ontology/socialike.owl/"+facebookID);
			 Property foafFirstName = model.getProperty("http://xmlns.com/foaf/0.1/firstName");
			 Property foafSurname = model.getProperty("http://xmlns.com/foaf/0.1/surName");
			
			 String[] elements = fullName.split(" ");
			 //Checking these lists are null or not
			 if(elements.length > 3)
			 {
				 //If the name is more than 3 words, last word is taken as surname, other words is taken as name
				 String nameText="";
				 for(int i=0; i < elements.length-1; i++)
					 if(elements[i] != null)
						 nameText += elements[i]+" ";
				 if(nameText != "")
				 {
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
				 if(elements[elements.length-1] != null)
				 {
					 String surnameText = elements[elements.length-1];
					 Literal surname = model.createLiteral(surnameText);
					 model.add(user, foafSurname, surname);
				 }
			 }
			 else if(elements.length == 3)
			 {
				 if((elements[0] != null)&&(elements[1]!= null))
				 {
					 String nameText = elements[0]+" "+elements[1];
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
				 else if ((elements[1] == null) && elements[0]!= null)
				 {
					 String nameText = elements[0];
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
				 if(elements[2] != null)
				 {
					 String surnameText = elements[2];
					 Literal surname = model.createLiteral(surnameText);
					 model.add(user, foafSurname, surname);
				 }
				 
			 }else if(elements.length == 2)
			 {
				 if((elements[0] != null))
				 {
					 String nameText = elements[0];
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
				 if(elements[1] != null)
				 {
					 String surnameText = elements[1];
					 Literal surname = model.createLiteral(surnameText);
					 model.add(user, foafSurname, surname);
				 }
			 } else if (elements.length == 1)
			 {
				 if((elements[0] != null))
				 {
					 String nameText = elements[0];
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
			 }
			 //Adding these structures into Person model
			 model.add(user, RDF.type,model.getResource(FOAF_NS+"Person"));
			 
			 Property foafKnows = model.getProperty("http://xmlns.com/foaf/0.1/knows");
			 ResultSet resultFriend = st3.executeQuery("SELECT uid2 FROM friend WHERE uid1 = "+facebookID);
			 //Adding friends of the user into model
			 while(resultFriend.next())
			 {
				 String friendID = resultFriend.getString("uid2");
				 Resource friend = model.createResource("http://semantic.ege.edu.tr/Ontology/socialike.owl/"+friendID);
				 model.add(user,foafKnows,friend);
			 }
			 System.out.println("Person with ID "+facebookID+" is added");
			 
			 
			 String interests = result.getString("interests");
			 if((interests != null)&&(!interests.isEmpty())&&(interests != ""))
			 {
				 String[] interestsArray = interests.split(",");
				 
				 Property topic_interest = model.getProperty("http://xmlns.com/foaf/0.1/topic_interest");
				 
				 for(int i = 0; i < interestsArray.length;i++)
				 {
					 
					 //Before adding we need to check for Allegrograph entity exists or not??
					 ArrayList<RDFNode> matchedEntities = freeTextMatch(interestsArray[i],model);
					 if(!(matchedEntities == null)&& !matchedEntities.isEmpty())
					 {
							 //We need to add the most relevant entity returned from AllegroGraph
							 //It is not the most relavant, it is the first one only.
							 //for(int j = 0; j < matchedEntities.size();j++)
						 	model.add(user, topic_interest, matchedEntities.get(0));
						 	
						 	//To catch how this matched entity is added to profile we need to add a new property 
						 	//model.add();
							System.out.println("Person with ID "+facebookID+" has DaKick interests "+matchedEntities.get(0)+" added");
					 }
					 //Search DBpedia
					 ArrayList<RDFNode> matchedDBpediaEntities = searchDBpediaABOXTBOXSeperated(interestsArray[i]);
					 String[] schemes = {"http","https"};
					 UrlValidator urlValidator = new UrlValidator(schemes);
					 if(!(matchedDBpediaEntities == null)&& !matchedDBpediaEntities.isEmpty())
					 {
							//We need to add the most relevant entity returned from AllegroGraph
							//It is not the most relavant, it is the first one only.
						
						 	if(urlValidator.isValid(matchedDBpediaEntities.get(0).toString()))
						 	{
						 		try {
						 			model.add(user, topic_interest, matchedDBpediaEntities.get(0));
						 			//This is TBOX gathering, if an ABOX comes from searchDBpedia() method, it just resolve sameAs, equivalent only
						 			String queryString = "PREFIX dbo:<http://dbpedia.org/ontology/>" + 
										 "PREFIX : <http://dbpedia.org/resource/>" + 
										 "PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#/>"+  
										 "SELECT ?s1 ?p ?o WHERE"
										 + "{"
										 	+ "{"
										 		+"<"+matchedDBpediaEntities.get(0)+"> (<http://www.w3.org/2000/01/rdf-schema#subClassOf>|<http://www.w3.org/1999/02/22-rdf-syntax-ns#>)* ?o.\r\n" + 
										 				"?s1 ?p ?o. \r\n" + 
										 				"FILTER NOT EXISTS{?s1 rdf:type ?o.}\r\n" + 
										 				"}\r\n" + 
										 				"UNION\r\n" + 
										 				"{\r\n" + 
										 				"<"+matchedDBpediaEntities.get(0)+"> (<http://www.w3.org/2000/01/rdf-schema#subClassOf>|<http://www.w3.org/1999/02/22-rdf-syntax-ns#>) ?o.\r\n" + 
										 				"?o ?p ?s1. \r\n" + 
										 				"}"
										 + "}";
								 	QueryExecution qe = new QueryEngineHTTP("http://dbpedia.org/sparql", queryString);
								 	try {
								 		// Set the DBpedia specific timeout.
								 		((QueryEngineHTTP)qe).addParam("timeout", "10000") ;
								 		com.hp.hpl.jena.query.ResultSet results = qe.execSelect();
								 		String[] schemesDBpedia = {"http","https"};
								 		UrlValidator urlValidatorDBpedia = new UrlValidator(schemesDBpedia);
								 		while (results.hasNext()) {
								 			QuerySolution dbpediaResult = results.next();
								 			RDFNode s = dbpediaResult.get("s1");
								 			RDFNode p = dbpediaResult.get("p");
								 			RDFNode o = dbpediaResult.get("o");
								 			if(urlValidatorDBpedia.isValid(s.toString()))
								 			{
								 				//This is where the meta graph will be added to the model
								 				//first it is needed to be added to the model or not
								 				//if(model.containsResource(s))
								 				model.add((Resource) s,model.getProperty(p.toString()),o);
								 				System.out.println(" Triple from DBpedia "+s.toString()+" "+p.toString()+" "+o.toString()+" is added. ");
								 				//derivativeClass = (Resource) s;
								 			}
								 		}
							
								 	}
								 	catch(Exception e)
								 	{
								 		e.printStackTrace();
								 	} 
						 			System.out.println("Person with ID "+facebookID+" has DBpedia interests "+matchedDBpediaEntities.get(0)+" added");
						 		}catch(Exception e)
						 		{
						 			e.printStackTrace();
						 		}
						 	}
					 }
					//What if there is no match of interest in these datasets?	 	
					//model.add(user, topic_interest, interestsArray[i]);
					//System.out.println("Person with ID "+facebookID+" has interests "+interestsArray[i]+" added");
				 }
			 }
		}
	}
	public void convertFOAFwithDBpediaAndMetaClassesExpanded() throws SQLException {
		Statement st = db.getCon().createStatement();
		ResultSet result = st.executeQuery("SELECT * FROM user");
		//ResultSet resultCount = st.executeQuery("SELECT COUNT(*) AS numberCount FROM user");
		//if(resultCount.next())
		//	System.out.println("Total number of users : "+resultCount.getString("numberCount"));
		model = connectAGraph();
		boolean continueOrNot=true;
		//For each user in user table
		while(result.next())
		{
			 
			 Statement st3 = db.getCon().createStatement();
			 String facebookID = result.getString("uid");
			 String fullName = result.getString("name");
			if(facebookID.equals("0 /*REDACTED_ID*/")||continueOrNot)
			{ 
				continueOrNot = true;
				//Creating ontology structures
			 Resource user = model.createResource("http://semantic.ege.edu.tr/Ontology/socialike.owl/"+facebookID);
			 Property foafFirstName = model.getProperty("http://xmlns.com/foaf/0.1/firstName");
			 Property foafSurname = model.getProperty("http://xmlns.com/foaf/0.1/surName");
			
			 String[] elements = fullName.split(" ");
			 //Checking these lists are null or not
			 if(elements.length > 3)
			 {
				 //If the name is more than 3 words, last word is taken as surname, other words is taken as name
				 String nameText="";
				 for(int i=0; i < elements.length-1; i++)
					 if(elements[i] != null)
						 nameText += elements[i]+" ";
				 if(nameText != "")
				 {
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
				 if(elements[elements.length-1] != null)
				 {
					 String surnameText = elements[elements.length-1];
					 Literal surname = model.createLiteral(surnameText);
					 model.add(user, foafSurname, surname);
				 }
			 }
			 else if(elements.length == 3)
			 {
				 if((elements[0] != null)&&(elements[1]!= null))
				 {
					 String nameText = elements[0]+" "+elements[1];
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
				 else if ((elements[1] == null) && elements[0]!= null)
				 {
					 String nameText = elements[0];
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
				 if(elements[2] != null)
				 {
					 String surnameText = elements[2];
					 Literal surname = model.createLiteral(surnameText);
					 model.add(user, foafSurname, surname);
				 }
				 
			 }else if(elements.length == 2)
			 {
				 if((elements[0] != null))
				 {
					 String nameText = elements[0];
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
				 if(elements[1] != null)
				 {
					 String surnameText = elements[1];
					 Literal surname = model.createLiteral(surnameText);
					 model.add(user, foafSurname, surname);
				 }
			 } else if (elements.length == 1)
			 {
				 if((elements[0] != null))
				 {
					 String nameText = elements[0];
					 Literal name = model.createLiteral(nameText);
					 model.add(user, foafFirstName, name);
				 }
			 }
			 //Adding these structures into Person model
			 model.add(user, RDF.type,model.getResource(FOAF_NS+"Person"));
			 
			 Property foafKnows = model.getProperty("http://xmlns.com/foaf/0.1/knows");
			 ResultSet resultFriend = st3.executeQuery("SELECT uid2 FROM friend WHERE uid1 = "+facebookID);
			 //Adding friends of the user into model
			 while(resultFriend.next())
			 {
				 String friendID = resultFriend.getString("uid2");
				 Resource friend = model.createResource("http://semantic.ege.edu.tr/Ontology/socialike.owl/"+friendID);
				 model.add(user,foafKnows,friend);
			 }
			 System.out.println("Person with ID "+facebookID+" is added");
			 //Semantify All Interests
			 String interests = result.getString("interests");
			 semantify(user, interests);
			 String music = result.getString("music");
			 semantify(user, music);
			 String movie = result.getString("movies");
			 semantify(user, movie);
			 String tv = result.getString("tv");
			 semantify(user, tv);
		}
		}
	}
	public void convertPreferenceswithDBpediaWithMetaClassesIndividualClassDetectionNew() {
		Statement st;
		try {
			st = db.getCon().createStatement();
			ResultSet result = st.executeQuery("SELECT * FROM page");
			model = connectAGraph();
			int counter = 0;
			while(result.next())
			{
				counter++;
				 //Creating the page from DB 
				 String pageID = result.getString("page_id");
				 String about = result.getString("about");
				 String pageName = result.getString("name");
				 String categories = result.getString("categories");
				 String description = result.getString("description");
				 String page_urlString = result.getString("page_url");
				 String type = result.getString("type");
				 PageTypeImp pageType = new PageTypeImp();
				 pageType.setTypeName(type);
				 pageType.getInfo();
				 
				 //CONVERT CATEGORY LIST TO INDIVIDUALS
				 ArrayList <Category> categoryList = new ArrayList<Category>();
				 String [] categoriesSplit = categories.split("\\W");
				 for(int j = 0; j < categoriesSplit.length;j++)
				 {
					 if(categoriesSplit[j].equals("id") || categoriesSplit[j] == " id" || categoriesSplit[j] == "id")
					 {
							String categoryName = "";
							for(int l = j+4; l < categoriesSplit.length && categoriesSplit[l]!=" " && !categoriesSplit[l].isEmpty() && categoriesSplit[l]!= null ; l++)
									categoryName += categoriesSplit[l]+" ";
							if(j + 4 > categoriesSplit.length)
								System.out.println("This is where index is out of bounds");
							Category newCategory = new Category(categoriesSplit[j+1], categoryName);
							if(!categoryList.contains(newCategory))
								categoryList.add(newCategory);
					}
				 }
				
				 //Creating Ontology Structures
				 //CREATE PAGE RESOURCE
				 //Do not create if there is one.
				 String pageQueryString = "ASK {" + 
							"  <"+FACEBOOKAPI_NS+pageID+"> rdf:type <"+FACEBOOKAPI_NS+"Page>." + 
							"}  ";
				AGQuery askSparql = AGQueryFactory.create(pageQueryString);
				QueryExecution basicSimQE = AGQueryExecutionFactory.create(askSparql, model);
				//Check if there is already a page with that ID
				if(!basicSimQE.execAsk())
				{
					 Resource pageInd = model.createResource(FACEBOOKAPI_NS+pageID);
					 //Page is added without any Page information about Facebook Page.
					 model.add(pageInd, RDF.type,model.getResource(FACEBOOKAPI_NS+"Page"));
					 System.out.println(counter+") Page "+ pageInd.getURI() +" created.");
					 
					 if(pageID.contains("0 /*REDACTED_ID*/") || pageID == "0 /*REDACTED_ID*/")
					 {
						 System.out.print("This is where it blows");
					 }
					 	
					 //Add Description
					 Property descriptionAnnotation = model.getProperty("http://purl.org/dc/elements/1.1/description");
					 //We need to trim the description due to length
					 if(description.length() > 100)
					 {
						 description = description.substring(0,100);
						 //How description will be ended?
					 }
					 model.add(pageInd, descriptionAnnotation, description);
					 
					 //Add about
					 Property aboutAnnotation = model.getProperty(RDFS+"comment");
					 model.add(pageInd,aboutAnnotation,about);
					 
					 //Add name to page
					 //There needs to be page name must be checked in order to remove blanks and other pruning
					 Property nameProperty = model.getProperty(DAKICK_NS+"name");
					 model.add(pageInd, nameProperty, pageName);
					 
					 //Add pageurl
					 Property pageURLProperty = model.getProperty(FACEBOOKAPI_NS+"page_url");
					 model.add(pageInd, pageURLProperty, page_urlString);
					 
					 //Search DAKICK & DBPEDIA for Page Individual Type
					 ArrayList<RDFNode> matchedDAKICKEntities = freeTextMatch(pageName,model);
					 if(!matchedDAKICKEntities.isEmpty()&& (matchedDAKICKEntities != null) && (matchedDAKICKEntities.get(0) != null)&&!(matchedDAKICKEntities.get(0).equals(pageInd)))
					 {
							 //We need to add the most relevant entity returned from AllegroGraph
							 //It is not the most relavant, it is the first one only.
							 //for(int j = 0; j < matchedEntities.size();j++)
							model.add(pageInd, RDF.type, matchedDAKICKEntities.get(0));
						 
					 }
					 //Search DBpedia
					 ArrayList<RDFNode> matchedDBpediaEntities = searchDBpediaABOXTBOXSeperated(pageName);
					 
					 if((matchedDBpediaEntities!=null)&!matchedDBpediaEntities.isEmpty())
					 {
							//We need to add the most relevant entity returned from AllegroGraph
							//It is not the most relavant, it is the first one only.
						 	model.add(pageInd, RDF.type, matchedDBpediaEntities.get(0));
					 }
				
					 //CREATE TYPE RESOURCE and ADD IT TO PAGE INDIVIDUAL
					 //if (model.containsResource(ResourceFactory.createResource(FACEBOOKAPI_NS+pageType.getTypeName()))) 
					 //Getting the categories if it exists
					String [] pageTypeListSplit = pageType.getTypeName().split("\\W");
					for(int j = 0; j < pageTypeListSplit.length;j++)
					{
						String pageTypeQueryString = "ASK { ?s <"+nameProperty+"> '"+pageTypeListSplit[j]+"'}";
						AGQuery askSparqlType = AGQueryFactory.create(pageTypeQueryString);
						QueryExecution pageTypeQE = AGQueryExecutionFactory.create(askSparqlType, model);
						if(!pageTypeQE.execAsk())
						{
							 //New Page Type Added
							 Resource pageTypeNew = model.createResource(FACEBOOKAPI_NS+pageTypeListSplit[j]);
							//If it is in DAKICK, type is connected.
							//Before adding we need to check for Allegrograph entity exists or not
							 ArrayList<RDFNode> matchedDAKICKEntities4PageType = freeTextMatch(pageTypeListSplit[j],model);
							 if(!matchedDAKICKEntities4PageType.isEmpty()&&(matchedDAKICKEntities4PageType != null)&&(matchedDAKICKEntities4PageType.get(0) != null))
							 {
									 //We need to add the most relevant entity returned from AllegroGraph
									 //It is not the most relavant, it is the first one only.
									 //for(int j = 0; j < matchedEntities.size();j++)
										 model.add(pageTypeNew, RDF.type, matchedDAKICKEntities4PageType.get(0));
								 
							 }
							 //Search DBpedia
							 ArrayList<RDFNode> matchedDBpediaEntities4PageType = searchDBpediaABOXTBOXSeperated(pageType.getTypeName());
							 if(!matchedDBpediaEntities4PageType.isEmpty()&&(matchedDBpediaEntities4PageType != null)&&(matchedDBpediaEntities4PageType.get(0) != null))
							 {
								//We need to add the most relevant entity returned from AllegroGraph
								//It is not the most relavant, it is the first one only.
							 	model.add(pageTypeNew, RDF.type, matchedDBpediaEntities4PageType.get(0));
							 }
							 //Again typename must be pruned.
							 model.add(pageTypeNew,nameProperty, pageType.getTypeName());
							 System.out.println("Page Type "+ pageTypeListSplit[j] +" added.");
							 //Page added
							 model.add(pageInd, RDF.type, pageTypeNew);
							 System.out.println("Page "+ pageInd.getURI() +" added.");
						 }else{
							 //only page added
							 model.add(pageInd, RDF.type, model.getResource(FACEBOOKAPI_NS+pageTypeListSplit[j]));
							 System.out.println("Only Page "+ pageName +" added.");
						 }
					}
					 
					 //List Categories and Add them to Allegrograph
					 Iterator<Category> categoryIterator = categoryList.iterator();
					 while(categoryIterator.hasNext())
					 {
						Category newCategory = categoryIterator.next();
						Property hasCategories = model.getProperty(FACEBOOKAPI_NS+"hasCategories");
						 //Getting the categories if it exists
						String categoryQueryString = "ASK {" + 
									"<"+FACEBOOKAPI_NS+newCategory.getId()+"> rdf:type ?o.}";
						AGQuery askSparqlCategoryCheck = AGQueryFactory.create(categoryQueryString);
						QueryExecution categoryQE = AGQueryExecutionFactory.create(askSparqlCategoryCheck, model);
						if(categoryQE.execAsk())
						{
							Resource categoryInd = model.getResource(FACEBOOKAPI_NS+newCategory.getId());
							model.add(pageInd, hasCategories, categoryInd);
						}else{
							 //If it does not exists, creating one and search it in DAKICK & DBPEDIA
							 Resource categoryIndTypeNew = model.createResource(FACEBOOKAPI_NS+newCategory.getId());
							 //Before adding we need to check for Allegrograph entity exists or not
							 ArrayList<RDFNode> matchedDAKICKEntities4Category = freeTextMatch(newCategory.getName(),model);
							 if(!matchedDAKICKEntities4Category.isEmpty() && (matchedDAKICKEntities4Category != null) && (matchedDAKICKEntities4Category.get(0) != null))
							 {
								//We need to add the most relevant entity returned from AllegroGraph
								//It is not the most relavant, it is the first one only.
								 model.add(categoryIndTypeNew, RDF.type, matchedDAKICKEntities4Category.get(0));
							 }
							 //If there is no match in Allegrograph?
							 //Search DBpedia
							 ArrayList<RDFNode> matchedDBpediaEntities4Category = searchDBpediaABOXTBOXSeperated(newCategory.getName());
							 if(!matchedDBpediaEntities4Category.isEmpty()&&(matchedDBpediaEntities4Category != null)&&(matchedDBpediaEntities4Category.get(0) != null))
							 {
								//We need to add the most relevant entity returned from AllegroGraph
								//It is not the most relavant, it is the first one only.
							 	model.add(categoryIndTypeNew, RDF.type, matchedDBpediaEntities4Category.get(0));
						 		
							 }
							 
							 //Again category typename must be pruned.
							 model.add(categoryIndTypeNew,nameProperty, newCategory.getName());
							 System.out.println("Category Type "+ categoryIndTypeNew.getURI() +" added.");
							 //Category added
							 model.add(pageInd, hasCategories, categoryIndTypeNew);
							 System.out.println("Page "+ pageInd.getURI() +" added.");
						}
					 }
				}
			}
		} catch (SQLException e) {
			
			e.printStackTrace();
		}
	}
	private ArrayList<RDFNode> searchDBpedia(String userInterest, AGModel model2) {
		
		//Remove blanks in userInterest word
		userInterest = userInterest.replaceAll("\\s+","");
		String[] interestArray = userInterest.split("/");
		if(interestArray.length > 1)
		{
			userInterest = interestArray[interestArray.length-1];
		}else {
			if(interestArray.length == 0)
				userInterest = interestArray[0];
		}
		userInterest = Normalizer.normalize(userInterest, Normalizer.Form.NFD);
		userInterest = userInterest.replaceAll("[^\\p{ASCII}]", "");
		userInterest = userInterest.replaceAll("\\p{M}", "");
		userInterest = userInterest.replaceAll("\\.", "");
		userInterest = userInterest.replaceAll("\\:", "");
		userInterest = userInterest.replaceAll("\\s+","");
		//userInterest = userInterest.replaceAll("\\(+","");
		//userInterest = userInterest.replaceAll("\\)+","");
		userInterest = userInterest.replaceAll("[0-9]","");
		userInterest = userInterest.replaceAll("[-:(].*?[)@]", "");
		userInterest = userInterest.replaceAll("\\@", "");
		userInterest = userInterest.replaceAll("\\-", "");
		userInterest = userInterest.replaceAll("\\&", "");
		userInterest = userInterest.replaceAll("\\!", "");
		userInterest = userInterest.replaceAll("\"", "");
		userInterest = userInterest.replaceAll("\\|", "");
		userInterest = userInterest.replaceAll("\\;", "");
		userInterest = userInterest.replaceAll("\\?", "");
		userInterest = userInterest.replaceAll("\\>", "");
		userInterest = userInterest.replaceAll("\\<", "");
		if(userInterest.length() > 1)
		{
			ArrayList<RDFNode> returnedResults = new ArrayList<RDFNode>();
			try {
				String queryString = "PREFIX dbo:<http://dbpedia.org/ontology/>" + 
									 "PREFIX : <http://dbpedia.org/resource/>" + 
									 "PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#/>"+ 
									 "PREFIX bif:<bif:>" + 
									 "SELECT ?interest WHERE"
									 + "{"
									 	+ "?interest ?p ?URI. "
									 	+ "FILTER(bif:contains(?URI,'"+userInterest+"'))."
									 + "}"
									 + "LIMIT 10";
				QueryExecution qe = new QueryEngineHTTP("http://dbpedia.org/sparql", queryString);
				try {
					// Set the DBpedia specific timeout.
			        ((QueryEngineHTTP)qe).addParam("timeout", "10000") ;
					com.hp.hpl.jena.query.ResultSet results = qe.execSelect();
					String[] schemes = {"http","https"};
					UrlValidator urlValidator = new UrlValidator(schemes);
					while (results.hasNext()) {
						QuerySolution result = results.next();
						RDFNode s = result.get("interest");
						if(urlValidator.isValid(s.toString()))
							returnedResults.add(s);
					}
					
				}
				catch(Exception e)
				{
					e.printStackTrace();
				} 
				
				finally {
					qe.close();
				}
			
				return returnedResults;
			}finally{}
		}
		return null;
	}
	public ArrayList<RDFNode> searchDBpediaABOXTBOXSeperated(String userInterest) {
		
		//Remove blanks in userInterest word
		userInterest = userInterest.replaceAll("\\s+","_");
		String[] interestArray = userInterest.split("/");
		if(interestArray.length > 1)
		{
			userInterest = interestArray[interestArray.length-1];
		}else {
			if(interestArray.length == 0)
				userInterest = interestArray[0];
		}
//		userInterest = Normalizer.normalize(userInterest, Normalizer.Form.NFD);
		//userInterest = userInterest.replaceAll("[^\\p{ASCII}]", "");
		//userInterest = userInterest.replaceAll("\\p{M}", "");
//		userInterest = userInterest.replaceAll("\\.", "");
//		userInterest = userInterest.replaceAll("\\:", "");
		userInterest = userInterest.replaceAll("\\s+","_");
		userInterest = userInterest.replaceAll("\\(+","");
		userInterest = userInterest.replaceAll("\\)+","");
//		userInterest = userInterest.replaceAll("[0-9]","");
//		userInterest = userInterest.replaceAll("[-:(].*?[)@]", "");
		userInterest = userInterest.replaceAll("\\@", "");
		userInterest = userInterest.replaceAll("\\-", "");
		userInterest = userInterest.replaceAll("\\&", "");
		userInterest = userInterest.replaceAll("\\!", "");
		userInterest = userInterest.replaceAll("\"", "");
		userInterest = userInterest.replaceAll("\\|", "");
		userInterest = userInterest.replaceAll("\\;", "");
		userInterest = userInterest.replaceAll("\\?", "");
//		userInterest = userInterest.replaceAll("\\>", "");
//		userInterest = userInterest.replaceAll("\\<", "");
		URLEncoder.encode(userInterest);
		if(userInterest.length() > 1)
		{
			ArrayList<RDFNode> returnedResults = new ArrayList<RDFNode>();
			//Find the interest is a DBpedia Concept or not.
			try {
				String queryStringTBOX = "PREFIX dbo:<http://dbpedia.org/ontology/>" + 
									 "PREFIX : <http://dbpedia.org/resource/>" + 
									 "PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#/>"
									 + "PREFIX owl: <http://www.w3.org/2002/07/owl#>"
									 + "PREFIX rdf: <http://www.w3.org/1999/02/22-rdf-syntax-ns#>"+ 
									 "PREFIX bif:<bif:>" + 
									 "SELECT ?interest (COUNT(?interest) as ?typeCount) WHERE"
									 + "{"
									 	+ "?interest ?p ?URI. "
									 	+ "?interest rdf:type owl:Class.\n"
									 	+ "FILTER(bif:contains(?URI,\"'"+userInterest+"'\")&&regex(str(?interest),\"^http://dbpedia.org/\"))."
									 + "}"
									 + "GROUP BY ?interest\n"
									 + "ORDER BY DESC(?typeCount)"
									 + "LIMIT 5";
				QueryExecution qe = new QueryEngineHTTP("http://dbpedia.org/sparql", queryStringTBOX);
				try {
					// Set the DBpedia specific timeout.
			        ((QueryEngineHTTP)qe).addParam("timeout", "10000") ;
					com.hp.hpl.jena.query.ResultSet results = qe.execSelect();
					String[] schemes = {"http","https"};
					UrlValidator urlValidator = new UrlValidator(schemes);
					while (results.hasNext()) 
					{
						QuerySolution result = results.next();
						RDFNode s = result.get("interest");
						if(urlValidator.isValid(s.toString()))
							returnedResults.add(s);
					}
					
				}
				catch(Exception e)
				{
					e.printStackTrace();
				} 
				
				finally {
					qe.close();
				}
				if(!(returnedResults == null)&& !returnedResults.isEmpty())
					return returnedResults;
				//Interest can be a Individual, ABOX, Query DBpedia
				String queryStringABOX = "PREFIX dbo:<http://dbpedia.org/ontology/>" + 
						 "PREFIX : <http://dbpedia.org/resource/>" + 
						 "PREFIX rdfs: <http://www.w3.org/2000/01/rdf-schema#/>"+ 
						 "PREFIX bif:<bif:>" + 
						 "SELECT ?interest (COUNT(?interest) as ?typeCount) WHERE"
						 + "{"
						 	+ "?interest ?p ?URI. "
						 	+ "?interest rdf:type ?class."
						 	+ "?class rdf:type owl:Class.\n"
						 	+ "FILTER(bif:contains(?URI,\"'"+userInterest+"'\")&&regex(str(?interest),\"^http://dbpedia.org/\"))."
						 + "}"
						 + "GROUP BY ?interest\n"
						 + "ORDER BY DESC(?typeCount)"
						 + "LIMIT 5";
				QueryExecution qeABOX= new QueryEngineHTTP("http://dbpedia.org/sparql", queryStringABOX);
				try {
					// Set the DBpedia specific timeout.
					((QueryEngineHTTP)qeABOX).addParam("timeout", "10000") ;
					com.hp.hpl.jena.query.ResultSet results = qeABOX.execSelect();
					String[] schemes = {"http","https"};
					UrlValidator urlValidator = new UrlValidator(schemes);
					while (results.hasNext()) 
					{
						QuerySolution result = results.next();
						RDFNode s = result.get("interest");
						if(urlValidator.isValid(s.toString()))
							returnedResults.add(s);
					}

				}catch(Exception e)
				{
					e.printStackTrace();
				} 
				
				finally {
					qe.close();
				}
				return returnedResults;
					
			}finally{}
			
		}
		return null;
	}
	public String checkDBpediaSpotlight(String pref1String) throws ParseException, IOException, JSONException {
		String uriValue = null;
		CloseableHttpClient httpclient = HttpClients.createDefault();
		HttpPost httpPost4DBpediaSpotlight= new HttpPost("http://model.dbpedia-spotlight.org/en/annotate");
		httpPost4DBpediaSpotlight.addHeader(new BasicHeader(HttpHeaders.CONTENT_TYPE, "application/x-www-form-urlencoded"));
		httpPost4DBpediaSpotlight.addHeader(new BasicHeader(HttpHeaders.ACCEPT, "application/json"));
		String body = "\"disambiguator=Document&confidence=0.0&support=1&text="+URLEncoder.encode(pref1String)+"\"";
        StringEntity bodyEntity = new StringEntity(body);
        httpPost4DBpediaSpotlight.setEntity(bodyEntity);
        //Query Neo4j service with the right preferences
        

        try {
        	CloseableHttpResponse responseDBpediaSpotlight = httpclient.execute(httpPost4DBpediaSpotlight);
        	
            //System.out.println(responseDBpediaSpotlight.getStatusLine());
            HttpEntity entity2 = responseDBpediaSpotlight.getEntity();
            // do something useful with the response body
            //System.out.println(entity2);
            if (entity2 != null) {
                String retSrc = EntityUtils.toString(entity2); 
                //System.out.println(retSrc);
                // parsing JSON
                JSONObject result = new JSONObject(retSrc); //Convert String to JSON Object
                JSONArray tokenList = result.getJSONArray("Resources");
                JSONObject nextToken = tokenList.getJSONObject(0);
                //Get Subject
                uriValue = nextToken.getString("@URI");
                System.out.println("Preference "+pref1String+" is matched with "+uriValue+" by DBpedia Spotlight");
                
             }
            // and ensure it is fully consumed
            EntityUtils.consume(entity2);

        }catch(Exception e)
        {
        	//Nothing Found
        }
        finally {
        }
		return uriValue;
	}
	public void convertPreferenceswithDBpediaSpotlight() throws ParseException, IOException, JSONException
	{
		Statement st;
		try {
			st = db.getCon().createStatement();
			ResultSet result = st.executeQuery("SELECT * FROM page");
			model = connectAGraph();
			while(result.next())
			{
				 
				 //Creating the page from DB 
				 String pageID = result.getString("page_id");
				 String about = result.getString("about");
				 String pageName = result.getString("name");
				 String description = result.getString("description");
				 String page_urlString = result.getString("page_url");
				 String type = result.getString("type");
				 PageTypeImp pageType = new PageTypeImp();
				 pageType.setTypeName(type);
				 pageType.getInfo();
				 String pageTypeQueryString = "ASK { <http://semantic.ege.edu.tr/Ontology/facebookgraphapi#"+pageID+"> rdf:type <http://semantic.ege.edu.tr/Ontology/facebookgraphapi#Page>}";
				 AGQuery askSparql = AGQueryFactory.create(pageTypeQueryString);
				 QueryExecution pageTypeQE = AGQueryExecutionFactory.create(askSparql, model);
				 if(!pageTypeQE.execAsk())
				 {
				
					 //Creating Ontology Structures
					 //CREATE PAGE RESOURCE
					 Resource pageInd = model.createResource(FACEBOOKAPI_NS+pageID);
					 //Page is added without any Page information about Facebook Page.
					 model.add(pageInd, RDF.type,model.getResource(FACEBOOKAPI_NS+"Page"));
					 //System.out.println("Page named "+pageName+" with URI "+ pageInd.getURI() +" created.");
					 if(pageID.contains("0 /*REDACTED_ID*/") || pageID == "0 /*REDACTED_ID*/")
					 {
						 System.out.print("This is where it blows");
					 }
					 	
					 //Add Description
					 Property descriptionAnnotation = model.getProperty("http://purl.org/dc/elements/1.1/description");
					 //We need to trim the description due to length
					 if(description.length() > 100)
					 {
						 description = description.substring(0,100);
						 //How description will be ended?
					 }
					 model.add(pageInd, descriptionAnnotation, description);
					 
					 //Add about
					 Property aboutAnnotation = model.getProperty(RDFS+"comment");
					 model.add(pageInd,aboutAnnotation,about);
					 
					 //Add name to page
					 //There needs to be page name must be checked in order to remove blanks and other pruning
					 Property nameProperty = model.getProperty(DAKICK_NS+"name");
					 model.add(pageInd, nameProperty, pageName);
					 
					 //Add pageurl
					 Property pageURLProperty = model.getProperty(FACEBOOKAPI_NS+"page_url");
					 model.add(pageInd, pageURLProperty, page_urlString);
	
					 //Search DBpedia Spotlight
					 String matchedDBpediaEntities = checkDBpediaSpotlight(pageName);
					 if(!(matchedDBpediaEntities == null)&& !matchedDBpediaEntities.isEmpty())
					 {
							//We need to add the most relevant entity returned from AllegroGraph
							//It is not the most relavant, it is the first one only.
						 	model.add(pageInd, RDF.type, matchedDBpediaEntities);
					 		//What if we add the first 5 relevant are?
						 	/*for(int j = 0; j < matchedEntities.size();j++)
							 {
								 model.add(pageInd, RDF.type, matchedEntities.get(j));
							 }*/
				 
					 }
				 }
				 
				 //CREATE TYPE RESOURCE and ADD IT TO PAGE INDIVIDUAL
				 //if (model.containsResource(ResourceFactory.createResource(FACEBOOKAPI_NS+pageType.getTypeName()))) 
				 //Getting the categories if it exists
				
//				String pageTypeQueryString = "ASK { ?s <"+nameProperty+"> '"+pageType.getTypeName()+"'}";
//				AGQuery askSparql = AGQueryFactory.create(pageTypeQueryString);
//				QueryExecution pageTypeQE = AGQueryExecutionFactory.create(askSparql, model);
//				if(!pageTypeQE.execAsk())
//				{
//					 //New Page Type Added
//					 Resource pageTypeNew = model.createResource(FACEBOOKAPI_NS+pageType.getTypeName());
//					 //Search DBpedia
//					 String matchedDBpediaEntities4PageType = checkDBpediaSpotlight(pageType.getTypeName());
//					 if(!(matchedDBpediaEntities4PageType == null)&& !matchedDBpediaEntities4PageType.isEmpty())
//					 {
//							//We need to add the most relevant entity returned from AllegroGraph
//							//It is not the most relavant, it is the first one only.
//						 	model.add(pageTypeNew, RDF.type, matchedDBpediaEntities4PageType);
//					 		//What if we add the first 5 relevant are?
//						 	/*for(int j = 0; j < matchedEntities.size();j++)
//							 {
//								 model.add(pageInd, RDF.type, matchedEntities.get(j));
//							 }*/
//				 
//					 }
//					 //Again typename must be pruned.
//					 model.add(pageTypeNew,nameProperty, pageType.getTypeName());
//					 System.out.println("Page Type "+ pageTypeNew.getURI() +" added.");
//					 //Page added
//					 model.add(pageInd, RDF.type, pageTypeNew);
//					 System.out.println("Page "+ pageInd.getURI() +" added.");
//				 }else{
//					 //only page added
//					 model.add(pageInd, RDF.type, model.getResource(FACEBOOKAPI_NS+pageType.getTypeName()));
//					 System.out.println("Page "+ pageName +" added.");
//				 }
//				 
//				 //List Categories and Add them to Allegrograph
//				 Iterator<Category> categoryIterator = categoryList.iterator();
//				 while(categoryIterator.hasNext())
//				 {
//					Category newCategory = categoryIterator.next();
//					Property hasCategories = model.getProperty(FACEBOOKAPI_NS+"hasCategories");
//					 //Getting the categories if it exists
//					String categoryQueryString = "ASK {" + 
//								"<"+FACEBOOKAPI_NS+newCategory.getId()+"> rdf:type ?o.}";
//					AGQuery askSparqlCategoryCheck = AGQueryFactory.create(categoryQueryString);
//					QueryExecution categoryQE = AGQueryExecutionFactory.create(askSparqlCategoryCheck, model);
//					if(categoryQE.execAsk())
//					{
//						Resource categoryInd = model.getResource(FACEBOOKAPI_NS+newCategory.getId());
//						model.add(pageInd, hasCategories, categoryInd);
//					}else{
//						 //If it does not exists, creating one and search it in DAKICK & DBPEDIA
//						 Resource categoryIndTypeNew = model.createResource(FACEBOOKAPI_NS+newCategory.getId());
//						 //Search DBpedia
//						 String matchedDBpediaEntities4Category = checkDBpediaSpotlight(newCategory.getName());
//						 if(!(matchedDBpediaEntities4Category == null)&& !matchedDBpediaEntities4Category.isEmpty())
//						 {
//								//We need to add the most relevant entity returned from AllegroGraph
//								//It is not the most relavant, it is the first one only.
//							 	model.add(categoryIndTypeNew, RDF.type, matchedDBpediaEntities4Category);
//						 		//What if we add the first 5 relevant are?
//							 	/*for(int j = 0; j < matchedEntities.size();j++)
//								 {
//									 model.add(pageInd, RDF.type, matchedEntities.get(j));
//								 }*/
//						 }
//						 
//						 //Again category typename must be pruned.
//						 model.add(categoryIndTypeNew,nameProperty, newCategory.getName());
//						 System.out.println("Category Type "+ categoryIndTypeNew.getURI() +" added.");
//						 //Category added
//						 model.add(pageInd, hasCategories, categoryIndTypeNew);
//						 System.out.println("Page "+ pageInd.getURI() +" added.");
//					 }
//				 }
				 
			}
		} catch (SQLException e) {
			
			e.printStackTrace();
		}
	}
	public void testsearchDBpedia(String searchString)
	{
		ArrayList<RDFNode> result = searchDBpediaABOXTBOXSeperated(searchString);
		for(int k=0;k < result.size();k++)
		{
			System.out.println("Result for search is "+result.get(k).toString());
		}
		return;
	}
	public void testPreferenceswithDBpediaSpotlight() throws ParseException, IOException, JSONException
	{
		Statement st;
		int notNullCounter = 0,totalCounter = 0;
		try {
			st = db.getCon().createStatement();
			ResultSet result = st.executeQuery("SELECT * FROM page");
			FileWriter fw = new FileWriter("spotlightResults.txt");

			while(result.next()&&totalCounter <20000)
			{
				 
				 //Creating the page from DB 
//				 String pageID = result.getString("page_id");
//				 String about = result.getString("about");
				 String pageName = result.getString("name");
//				 String description = result.getString("description");
//				 String page_urlString = result.getString("page_url");
//				 String type = result.getString("type");
//				 PageTypeImp pageType = new PageTypeImp();
//				 pageType.setTypeName(type);
//				 pageType.getInfo();
				 totalCounter++;
				 //Search DBpedia Spotlight
				 String matchedDBpediaEntities = checkDBpediaSpotlight(pageName);
				 if(matchedDBpediaEntities != null)
				 {
					 	notNullCounter++;
				 }
				 //System.out.println("Current Ratio is "+notNullCounter+" out of "+totalCounter);
				fw.write(notNullCounter+" "+totalCounter+"\n");	
			}
			System.out.println("Total semantification is "+notNullCounter+" percentage");
			
			fw.close();
		} catch (SQLException e) {
			
			e.printStackTrace();
		}
	}
	public void testPreferencesFromOntologywithDBpediaSpotlight() throws ParseException, IOException, JSONException
	{
		model = connectAGraph();
		int notNullCounter = 0,totalCounter = 0;
		FileWriter fw = new FileWriter("spotlightResultsOntology.txt");
		String queryString = "# View triples\r\n" + 
				"SELECT DISTINCT ?page ?name {?page <http://semantic.dakick.com/resource/name> ?name. "
				+ "?s foaf:topic_interest ?page."
				+ "?page rdf:type <http://semantic.ege.edu.tr/Ontology/facebookgraphapi#Page>.}";
		
		AGQuery sparql = AGQueryFactory.create(queryString);
		QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);

		com.hp.hpl.jena.query.ResultSet results = qe.execSelect();
		while (results.hasNext()) 
		{
			totalCounter++;
			QuerySolution result = results.next();
			String pageName = result.get("name").toString();
			String matchedDBpediaEntities = checkDBpediaSpotlight(pageName);
			 if(matchedDBpediaEntities != null)
			 {
				 	notNullCounter++;
			 }
			 //System.out.println("Current Ratio is "+notNullCounter+" out of "+totalCounter);
			fw.write(notNullCounter+" "+totalCounter+"\n");	
		}
		System.out.println("Total semantification is "+notNullCounter+" percentage");
		fw.close();
	}
	public void clearRecursiveTyping() {
		model = connectAGraph();
		String queryString = "# FALSE RECURSIVE SEMANTIFICATION\r\n" + 
				"SELECT ?s1 { ?s1 rdf:type ?s1 .}";
		AGQuery sparql = AGQueryFactory.create(queryString);
		QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
		try {
			com.hp.hpl.jena.query.ResultSet results = qe.execSelect();
			while (results.hasNext()) 
			{
				QuerySolution result = results.next();
				RDFNode s = result.get("s1");
				model.remove((Resource) s,RDF.type,s);
			}
		}catch(Exception ex)
		{
			System.out.println(ex.toString());
		}
	}
	public void clearFalseTyping() {
		model = connectAGraph();
		String queryString = "# FALSE RECURSIVE SEMANTIFICATION\r\n" + 
				"SELECT DISTINCT ?s1 ?s2 { ?s1 rdf:type ?s2 . ?s1 rdf:type fb:Page.?s2 rdf:type fb:Page.}";
		AGQuery sparql = AGQueryFactory.create(queryString);
		QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
		try {
			com.hp.hpl.jena.query.ResultSet results = qe.execSelect();
			while (results.hasNext()) 
			{
				QuerySolution result = results.next(); 
				RDFNode s1 = result.get("s1");
				RDFNode s2 = result.get("s2");
				model.remove((Resource) s1,RDF.type,s2);
				model.add((Resource) s1,OWL.sameAs,s2);
			}
		}catch(Exception ex)
		{
			System.out.println(ex.toString());
		}
	}
	public void addOWLCLASStoRDFTYPE() {
		model = connectAGraph();
		String queryString = "SELECT DISTINCT ?s2 { ?s1 rdf:type ?s2. ?s1 rdf:type fb:Page. FILTER NOT EXISTS{?s2 a owl:Class} FILTER(regex(str(?s2),\"http://semantic.ege.edu.tr/Ontology/facebookgraphapi\"))}";
		AGQuery sparql = AGQueryFactory.create(queryString);
		QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
		try {
			com.hp.hpl.jena.query.ResultSet results = qe.execSelect();
			while (results.hasNext()) 
			{
				QuerySolution result = results.next();
				RDFNode s2 = result.get("s2");
				model.add((Resource) s2,RDF.type,OWL.Class);
			}
		}catch(Exception ex)
		{
			System.out.println(ex.toString());
		}
		String queryString2 = "SELECT DISTINCT ?s1 ?s2 { ?s1 rdf:type ?s2. ?s1 rdf:type fb:Page. FILTER NOT EXISTS{?s2 a owl:Class} FILTER(!regex(str(?s2),\"http://semantic.ege.edu.tr/Ontology/facebookgraphapi\"))}";
		AGQuery sparql2 = AGQueryFactory.create(queryString2);
		QueryExecution qe2 = AGQueryExecutionFactory.create(sparql2, model);
		try {
			com.hp.hpl.jena.query.ResultSet results = qe2.execSelect();
			while (results.hasNext()) 
			{
				QuerySolution result = results.next();
				RDFNode s1 = result.get("s1");
				RDFNode s2 = result.get("s2");
				model.remove((Resource) s1,RDF.type,s2);
				model.add((Resource) s1, OWL.sameAs,s2);
			}
		}catch(Exception ex)
		{
			System.out.println(ex.toString());
		}
		String queryString3 = "SELECT DISTINCT ?metaP WHERE{\r\n" + 
				"  ?person foaf:topic_interest ?p.\r\n" + 
				"  ?p rdf:type|rdfs:subClassOf ?metaP.\r\n" + 
				"  #?metaP a owl:Class.\r\n" + 
				"  #?metaP rdf:type|rdfs:subClassOf ?metaMetaP.\r\n" + 
				"  FILTER(?metaP != owl:Class&&!regex(str(?metaP),\"^http://www.wikidata.org/entity/\")&&!regex(str(?metaP),\"^http://umbel.org/umbel/\")&&!regex(str(?metaP),\"^http://dbpedia.org/class/yago/\"))\r\n" + 
				"  FILTER NOT EXISTS{?metaP a owl:Class.}\r\n" + 
				"}";
		AGQuery sparql3 = AGQueryFactory.create(queryString3);
		QueryExecution qe3 = AGQueryExecutionFactory.create(sparql3, model);
		try {
			com.hp.hpl.jena.query.ResultSet results = qe3.execSelect();
			while (results.hasNext()) 
			{
				QuerySolution result = results.next();
				RDFNode s2 = result.get("metaP");
				model.add((Resource) s2,RDF.type,OWL.Class);
			}
		}catch(Exception ex)
		{
			System.out.println(ex.toString());
		}
	}
}
