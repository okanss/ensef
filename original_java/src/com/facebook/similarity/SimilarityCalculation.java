package com.facebook.similarity;

import static java.lang.System.out;

import java.io.IOException;
import java.io.UnsupportedEncodingException;

import gov.nist.msi.ssmpi.similarity.impl.SSTop_WN_Cosine;
import gov.nist.msi.ssmpi.similarity.StringSimilarity;

import java.sql.SQLException;
import java.util.ArrayList;

import org.apache.http.HttpEntity;
import org.apache.http.HttpHeaders;
import org.apache.http.ParseException;
import org.apache.http.client.ClientProtocolException;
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
import com.hp.hpl.jena.query.ResultSet;
import com.hp.hpl.jena.rdf.model.Literal;
import com.hp.hpl.jena.rdf.model.Property;
import com.hp.hpl.jena.rdf.model.RDFNode;
import com.hp.hpl.jena.rdf.model.Resource;
import com.hp.hpl.jena.rdf.model.Statement;
import com.hp.hpl.jena.rdf.model.StmtIterator;
import com.hp.hpl.jena.vocabulary.RDF;

public class SimilarityCalculation {
	static FillDatabase db;
	public AGModel model;
	//INFORMATION ABOUT THE ALLEGROGRAPH SERVER
	//static private final String SERVER_URL = "REDACTED";
	static private final String SERVER_URL = "REDACTED";
	static private final String CATALOG_ID = "/";
	//static private final String REPOSITORY_ID = "DAKICK";
	static private final String REPOSITORY_ID = "FBDATA";
	static private final String USERNAME = "REDACTED";
	static private final String PASSWORD = "REDACTED";
	//static private final String TEMPORARY_DIRECTORY = "";
	//NAMESPACE FOR SPARQL QUERIES
	static private ArrayList<SimilarityPair> similarityValues = new ArrayList<SimilarityPair>();
	static private String MY_FOAF_NS = "http://semantic.ege.edu.tr/Ontology/foaf_proje.owl/";
	static final String FOAF_NS = "http://xmlns.com/foaf/0.1/";
	static final String SIM_NS = "http://purl.org/ontology/similarity/";
	static final String FACEBOOKAPI_NS = "http://semantic.ege.edu.tr/Ontology/facebookgraphapi#";
	static StringSimilarity stringSim;
	static java.sql.Statement st= null;
	static private RDFNode centralPointOfNetwork;
	private Resource centralPointOfPeopleNetwork;
	private HttpPost httpPost4Neo4j;
	private CloseableHttpClient httpclient;
	public SimilarityCalculation() throws Exception, SQLException
	{
		//MySQL Initialization
		db = new FillDatabase();
		//AllegroGraph Initialization
		model = ConnectAGraph();
		//Central Point with the most preference is calculated at start
		centralPointOfNetwork = getCentralPointwithMostPreference();
		centralPointOfPeopleNetwork = getCentralPointOfKnowsNetwork();
		System.out.println(" Model was created with connection to "+SERVER_URL);
		//Semantic Relatedness Checking Service Initialization
		httpPost4Neo4j = new HttpPost("http://localhost:8081/path/single");
        httpPost4Neo4j.addHeader(new BasicHeader(HttpHeaders.CONTENT_TYPE, "application/json"));
        httpclient = HttpClients.createDefault();    
        System.out.println(" HTTPClient was created with connection to http://localhost:8081/path/single");
	}
	public SimilarityCalculation(String databaseName) throws Exception, SQLException
	{
		db = new FillDatabase(databaseName);
		model = ConnectAGraph();
		centralPointOfNetwork = getCentralPointwithMostPreference();
		centralPointOfPeopleNetwork = getCentralPointOfKnowsNetwork();
		System.out.println(" Model was created with connection to "+SERVER_URL);
	}
	private Resource getCentralPointOfKnowsNetwork() {

		String queryStringTopicInterest = "SELECT ?referencedPerson (COUNT(?referencedPerson) as ?referencedPersonCount) WHERE{"
                           +" {"
                           +" ?referencingPerson foaf:knows ?referencedPerson."
                           +" }"
                           +" UNION"
                           +" {"
                           +" ?referencedPerson foaf:knows ?referencedPerson2."                  
 						   +"}"
                           +"}"
                           +" GROUP BY ?referencedPerson"
                           +" ORDER BY DESC(?referencedPersonCount)";
		AGQuery sparql = AGQueryFactory.create(queryStringTopicInterest);
		QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
		try {
			ResultSet results = qe.execSelect();
			if (results.hasNext()) {
				return results.next().getResource("referencedPerson");
			}
		}catch(Exception e)
		{
			System.out.println(e.toString());
		}
		return null;
	}
	private AGModel ConnectAGraph() throws SQLException {
		AGModel dakickModel = null;
		try {
			st = db.getCon().createStatement();
			AGServer server = new AGServer(SERVER_URL,USERNAME,PASSWORD);
			AGCatalog catalog = server.getCatalog(CATALOG_ID);
			AGRepository dakickRepository = catalog.openRepository(REPOSITORY_ID);
			AGRepositoryConnection dakickConn = dakickRepository.getConnection(); 
			AGGraphMaker dakickMaker = new AGGraphMaker(dakickConn);
			AGGraph dakickGraph = dakickMaker.getGraph();
			dakickModel = new AGModel(dakickGraph);
			stringSim = new SSTop_WN_Cosine();
			//stringSim = new SSTop_WN_Cosine();
			
			
		} catch (RepositoryException e) {
			e.printStackTrace();
		}
		
		return dakickModel;
	}
	private int getURLbyID(RDFNode s) {
		String[] a = s.toString().split("/");
		return Integer.parseInt(a[a.length-1]);
	}
	private ResultSet getParents(RDFNode s)
	{
		AGModel smodel = (AGModel)s.getModel();
		//Parent relationship is a type relationship or subClassOf relationship
		String queryString = "SELECT ?o WHERE {{<"+ s.toString() +"> rdf:type ?o.} UNION {<"+ s.toString() +"> rdfs:subClassOf ?o.}}";
		AGQuery sparql = AGQueryFactory.create(queryString);
		QueryExecution qe = AGQueryExecutionFactory.create(sparql, smodel);
		try {
			ResultSet results = qe.execSelect();
			return results;
		}catch(Exception e)
		{
			System.out.println(e.toString());
		}
		return null;
		
	}
	public SimilarityMatrix calculateBasicSimilarityWithQuery() throws ClassNotFoundException, SQLException
	{
		Property subject = model.getProperty(SIM_NS+"subject");
		Property object = model.getProperty(SIM_NS+"object");
		Property weight = model.getProperty(SIM_NS+"weight");
		Property method = model.getProperty(SIM_NS+"method");
		Resource AssociationClass = model.getResource(SIM_NS+"Association");
		Resource basicSimilarity = model.getResource(SIM_NS+"BasicSimilarity");
		
		try {
			//Get all Person
			String queryString = "select DISTINCT ?s1 ?s2 (COUNT(?o)as ?pref) WHERE {?s1 foaf:topic_interest ?o.\n" + 
					"                                            ?s2 foaf:topic_interest ?o.\n" + 
					"                    						?s1 rdf:type foaf:Person.\n" + 
					"                                            ?s2 rdf:type foaf:Person.\n" + 
					"                                           FILTER NOT EXISTS {\n" + 
					"     											?o rdf:type <http://semantic.ege.edu.tr/Ontology/facebookgraphapi#Page>.}\n" + 
					"                                            }\n" + 
					"GROUP BY ?s1 ?s2\n";
			AGQuery sparql = AGQueryFactory.create(queryString);
			QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
			try {
				ResultSet results = qe.execSelect();
				//For each person
				while (results.hasNext()) 
				{
					
					QuerySolution result = results.next();
					RDFNode person1 = result.get("s1");
					RDFNode person2 = result.get("s2");
					Literal samePrefCount = (Literal) result.get("pref");
					double prefCount = samePrefCount.getDouble();
					
					double similarity1Value = 0.0, similarity2Value = 0.0;
					//Get count of preferences for first person
					String prefQueryString1 = "select (COUNT(?o)as ?prefCount1) (COUNT(?o2)as ?prefCount2) WHERE {\n" + 
							"                                            {\n" + 
							"  											<"+person1+"> foaf:topic_interest ?o.\n" + 
							"                                           <"+person1+"> rdf:type foaf:Person.\n" + 
							"                                           FILTER NOT EXISTS {\n" + 
							"     											?o rdf:type <http://semantic.ege.edu.tr/Ontology/facebookgraphapi#Page>.\n" + 
							"                                           		\n" + 
							"                                           }\n" + 
							"                                            }UNION{\n" + 
							"                                              <"+person2+"> foaf:topic_interest ?o2.\n" + 
							"                                              <"+person2+"> rdf:type foaf:Person.\n" + 
							"                                              FILTER NOT EXISTS {\n" + 
							"     											\n" + 
							"                                           		?o2 rdf:type <http://semantic.ege.edu.tr/Ontology/facebookgraphapi#Page>.\n" + 
							"                                           }\n" + 
							"                                              }\n" + 
							"  }";
					AGQuery prefSparql = AGQueryFactory.create(prefQueryString1);
					QueryExecution prefQE = AGQueryExecutionFactory.create(prefSparql, model);
					ResultSet resultsPref1Check = prefQE.execSelect();
					QuerySolution countResult1 = resultsPref1Check.next(); 
					Literal prefCount1 = (Literal) countResult1.get("prefCount1");
					Literal prefCount2 = (Literal) countResult1.get("prefCount2");
					double pref1Count = prefCount1.getDouble();
					double pref2Count = prefCount2.getDouble();
					
					//Creation of similarity constructs for similarity representation
					Resource similarity1Individual = model.createResource("http://purl.org/ontology/similarity/"+person1+person2);
					model.add(similarity1Individual, RDF.type,AssociationClass);
					model.add(similarity1Individual,subject,person1);
					model.add(similarity1Individual,object,person2);
					
					Resource similarity1BasicIndividual = model.createResource("http://purl.org/ontology/similarity/BasicSimilarityOf"+person1+person2);
					model.add(similarity1BasicIndividual, RDF.type, basicSimilarity);
					model.add(similarity1Individual,method,similarity1BasicIndividual);
					
					similarity1Value = prefCount/pref1Count;
					
					//Preference based similarity value is added.
					model.add(similarity1BasicIndividual,weight,model.createTypedLiteral(new Double(similarity1Value)));
					System.out.println("<" + person1 +"> and <"+person2+"> are "+similarity1Value+" similar in Basic Similarity..");
					
					//Creation of similarity constructs for similarity representation
					Resource similarity2Individual = model.createResource("http://purl.org/ontology/similarity/"+person2+person1);
					model.add(similarity2Individual, RDF.type,AssociationClass);
					model.add(similarity2Individual,subject,person2);
					model.add(similarity2Individual,object,person1);
					
					Resource similarity2BasicIndividual = model.createResource("http://purl.org/ontology/similarity/BasicSimilarityOf"+person2+person1);
					model.add(similarity2BasicIndividual, RDF.type, basicSimilarity);
					model.add(similarity2Individual,method,similarity2BasicIndividual);
					
					similarity2Value = prefCount/pref2Count;
					
					//Preference based similarity value is added.
					model.add(similarity2BasicIndividual,weight,model.createTypedLiteral(new Double(similarity2Value)));
					System.out.println("<" + person1 +"> and <"+person2+"> are "+similarity1Value+" similar in Basic Similarity..");
				}
			} finally {
				qe.close();
			}
		} finally {
			model.close();
		}
		
		return null;

	}
	public SimilarityMatrix calculatePageSimilarityWithQuery() throws ClassNotFoundException, SQLException
	{
		Property subject = model.getProperty(SIM_NS+"subject");
		Property object = model.getProperty(SIM_NS+"object");
		Property weight = model.getProperty(SIM_NS+"weight");
		Property method = model.getProperty(SIM_NS+"method");
		Resource AssociationClass = model.getResource(SIM_NS+"Association");
		Resource pageSimilarity = model.getResource(SIM_NS+"PageSimilarity");
		
		try {
			//Get all Person
			String queryString = "select ?s1 ?s2 (COUNT(?o)as ?pref) WHERE {?s1 foaf:topic_interest ?o.\n" + 
					"                                            ?s2 foaf:topic_interest ?o.\n" + 
					"                    						?s1 rdf:type foaf:Person.\n" + 
					"                                            ?s2 rdf:type foaf:Person.\n" + 
					"                                          	?o rdf:type <http://semantic.ege.edu.tr/Ontology/facebookgraphapi#Page>.\n" + 
					"                                            }\n" + 
					"GROUP BY ?s1 ?s2\n" + 
					"\n" + 
					"" ;
			AGQuery sparql = AGQueryFactory.create(queryString);
			QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
			try {
				ResultSet results = qe.execSelect();
				//For each person
				while (results.hasNext()) 
				{
					
					QuerySolution result = results.next();
					RDFNode person1 = result.get("s1");
					RDFNode person2 = result.get("s2");
					Literal samePrefCount = (Literal) result.get("pref");
					double prefCount = samePrefCount.getDouble();
					
					double similarity1Value = 0.0, similarity2Value = 0.0;
					//Get count of preferences for first person
					String prefQueryString1 = "select (COUNT(?o)as ?prefCount1) (COUNT(?o2)as ?prefCount2) WHERE {\n" + 
							"                                            {\n" + 
							"  												<"+person1+"> foaf:topic_interest ?o.\n" + 
							"                                           	<"+person1+"> rdf:type foaf:Person.\n" + 
							"                                           	?o rdf:type <http://semantic.ege.edu.tr/Ontology/facebookgraphapi#Page>.\n" + 
							"                                            }UNION{\n" + 
							"                                              <"+person2+"> foaf:topic_interest ?o2.\n" + 
							"                                              <"+person2+"> rdf:type foaf:Person.\n" + 
							"                                               ?o2 rdf:type <http://semantic.ege.edu.tr/Ontology/facebookgraphapi#Page>.\n" + 
							"                                              }\n" + 
							"  }";
					AGQuery prefSparql = AGQueryFactory.create(prefQueryString1);
					QueryExecution prefQE = AGQueryExecutionFactory.create(prefSparql, model);
					ResultSet resultsPref1Check = prefQE.execSelect();
					QuerySolution countResult1 = resultsPref1Check.next(); 
					Literal prefCount1 = (Literal) countResult1.get("prefCount1");
					Literal prefCount2 = (Literal) countResult1.get("prefCount2");
					double pref1Count = prefCount1.getDouble();
					double pref2Count = prefCount2.getDouble();
					
					//Creation of similarity constructs for similarity representation
					Resource similarity1Individual = model.createResource("http://purl.org/ontology/similarity/"+person1+person2);
					model.add(similarity1Individual, RDF.type,AssociationClass);
					model.add(similarity1Individual,subject,person1);
					model.add(similarity1Individual,object,person2);
					
					Resource similarity1PageIndividual = model.createResource("http://purl.org/ontology/similarity/PageSimilarityOf"+person1+person2);
					model.add(similarity1PageIndividual, RDF.type, pageSimilarity);
					model.add(similarity1Individual,method,similarity1PageIndividual);
					
					similarity1Value = prefCount/pref1Count;
					
					//Preference based similarity value is added.
					model.add(similarity1PageIndividual,weight,model.createTypedLiteral(new Double(similarity1Value)));
					System.out.println("<" + person1 +"> and <"+person2+"> are "+similarity1Value+" similar in Page Similarity..");
					
					//Creation of similarity constructs for similarity representation
					Resource similarity2Individual = model.createResource("http://purl.org/ontology/similarity/"+person2+person1);
					model.add(similarity2Individual, RDF.type,AssociationClass);
					model.add(similarity2Individual,subject,person2);
					model.add(similarity2Individual,object,person1);
					
					Resource similarity2PageIndividual = model.createResource("http://purl.org/ontology/similarity/PageSimilarityOf"+person2+person1);
					model.add(similarity2PageIndividual, RDF.type, pageSimilarity);
					model.add(similarity2Individual,method,similarity2PageIndividual);
					
					similarity2Value = prefCount/pref2Count;
					
					//Preference based similarity value is added.
					model.add(similarity2PageIndividual,weight,model.createTypedLiteral(new Double(similarity2Value)));
					System.out.println("<" + person1 +"> and <"+person2+"> are "+similarity1Value+" similar in Page Similarity..");
				}
			} finally {
				qe.close();
			}
		} finally {
			model.close();
		}
		
		return null;

	}
	
	public SimilarityMatrix calculateBasicSimilarityWithNoPreChecking() throws ClassNotFoundException, SQLException
	{
		Property subject = model.getProperty(SIM_NS+"subject");
		Property object = model.getProperty(SIM_NS+"object");
		Property weight = model.getProperty(SIM_NS+"weight");
		Property method = model.getProperty(SIM_NS+"method");
		Resource AssociationClass = model.getResource(SIM_NS+"Association");
		Resource basicSimilarity = model.getResource(SIM_NS+"BasicSimilarity");
		
		try {
			//Get all Person
			String queryString = "select ?s (COUNT(?o) as ?preference) WHERE {?s foaf:topic_interest ?o.\n" + 
					"                    						?s rdf:type foaf:Person.\n" + 
					"                                           FILTER NOT EXISTS {\n" + 
					"     											?o rdf:type <http://semantic.ege.edu.tr/Ontology/facebookgraphapi#Page>.}\n" + 
					"                                            }\n" + 
					"           \n" + 
					"GROUP BY ?s\n" + 
					"ORDER BY DESC (?preference)\n" + 
					"LIMIT 50";
			AGQuery sparql = AGQueryFactory.create(queryString);
			QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
			try {
				ResultSet results = qe.execSelect();
				//For each person
				while (results.hasNext()) 
				{
					
					QuerySolution result = results.next();
					RDFNode person1 = result.get("s");
					double pref1Count=0;
					//Get all preferences for first person
					String prefQueryString = "PREFIX FB:<http://semantic.ege.edu.tr/Ontology/facebookgraphapi#>"
							+ "SELECT ?o WHERE "
							+ "{<"+person1+"> <"+FOAF_NS+"topic_interest> ?o."
							+ " FILTER NOT EXISTS"
							+ 	"{" + 
									"?o rdf:type FB:Page."
							+ 	"}"
							+ "}";
					AGQuery prefSparql = AGQueryFactory.create(prefQueryString);
					QueryExecution prefQE = AGQueryExecutionFactory.create(prefSparql, model);
					ResultSet resultsPref1Check = prefQE.execSelect();
					//If Person has any interest 
					if(resultsPref1Check.hasNext())
					{
						//ResultSet resultsPref = prefQE.execSelect();
						// System.out.format("%s %s %s\n", s, p, o);
						//System.out.println(" { <" + s1 +">  <"+o1+"> }");
						
						//We create a personal similarity feature for all people
						//PersonalSimilarity pSim =  new PersonalSimilarity(s);
						QueryExecution qe2 = AGQueryExecutionFactory.create(sparql, model);
						
						try{
							//Get the other people to calculate similarity
							ResultSet results2 = qe2.execSelect();
							while(results2.hasNext())
							{
								QuerySolution result2 = results2.next();
								RDFNode person2 = result2.get("s");
								//double pref2Count = 0; 
								double similarityCount = 0;
								double similarity1Value = 0;
								//double similarity2Value = 0;
									
								//Get all preferences for other people
								String prefQueryString2 = "PREFIX FB:<http://semantic.ege.edu.tr/Ontology/facebookgraphapi#>"
										+ "SELECT ?o WHERE "
										+ "{<"+person2+"> <"+FOAF_NS+"topic_interest> ?o."
										+ " FILTER NOT EXISTS"
										+ 	"{" + 
												"?o rdf:type FB:Page."
										+ 	"}"
										+ "}";
								AGQuery prefSparql2 = AGQueryFactory.create(prefQueryString2);
								QueryExecution prefQE2 = AGQueryExecutionFactory.create(prefSparql2, model);
								ResultSet resultsPref2Check = prefQE2.execSelect();
								//If Person2 has any interest
								if(resultsPref2Check.hasNext())
								{
									String pageQueryString = "ASK {" + 
											"  <http://purl.org/ontology/similarity/BasicSimilarityOf"+person1+person2+"> ?p ?o." + 
											"}  ";
									AGQuery askSparql = AGQueryFactory.create(pageQueryString);
									QueryExecution basicSimQE = AGQueryExecutionFactory.create(askSparql, model);
									if(!basicSimQE.execAsk())
									{
										if(!person1.toString().equals(person2.toString()))
										{
												ResultSet resultsPref = prefQE.execSelect();
												pref1Count = 0;
												while(resultsPref.hasNext())
												{
													QuerySolution resultPrefs = resultsPref.next();
													RDFNode o1 = resultPrefs.get("o");
													//This count must be based on Person1 because of personal similarity calculation
													
													pref1Count++;
													ResultSet resultsPref2 = prefQE2.execSelect();
													//pref2Count = 0;
													while(resultsPref2.hasNext())
													{
														QuerySolution resultPrefs2 = resultsPref2.next();
														RDFNode o2 = resultPrefs2.get("o");

														//pref2Count++;
														//They have a same preference
														if(o1.toString().equals(o2.toString()))
														{
															//Same Preference
															similarityCount++;
														}
													}
												}
												if(similarityCount!= 0)
												{
													//Creation of similarity constructs for similarity representation
													Resource similarity1Individual = model.createResource("http://purl.org/ontology/similarity/"+person1+person2);
													model.add(similarity1Individual, RDF.type,AssociationClass);
													model.add(similarity1Individual,subject,person1);
													model.add(similarity1Individual,object,person2);
													
													Resource similarity1BasicIndividual = model.createResource("http://purl.org/ontology/similarity/BasicSimilarityOf"+person1+person2);
													model.add(similarity1BasicIndividual, RDF.type, basicSimilarity);
													model.add(similarity1Individual,method,similarity1BasicIndividual);
													
													similarity1Value = similarityCount/pref1Count;
													
													//Preference based similarity value is added.
													model.add(similarity1BasicIndividual,weight,model.createTypedLiteral(new Double(similarity1Value)));
													System.out.println("<" + person1 +"> and <"+person2+"> are "+similarity1Value+" similar in Basic Similarity..");
	
												}
											}
										}
									}
								}
						}catch(Exception e){
							System.out.println(e.toString());
						}
					}
				}
			} finally {
				qe.close();
			}
		} finally {
			model.close();
		}
		
		return null;

	}
	public SimilarityMatrix calculateBasicSimilarity() throws ClassNotFoundException, SQLException
	{
		Property subject = model.getProperty(SIM_NS+"subject");
		Property object = model.getProperty(SIM_NS+"object");
		Property weight = model.getProperty(SIM_NS+"weight");
		Property method = model.getProperty(SIM_NS+"method");
		Resource AssociationClass = model.getResource(SIM_NS+"Association");
		Resource basicSimilarity = model.getResource(SIM_NS+"BasicSimilarity");
		
		try {
			//Get all Person
			String queryString = "SELECT ?s WHERE {?s rdf:type <"+FOAF_NS+"Person>.}";
			AGQuery sparql = AGQueryFactory.create(queryString);
			QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
			try {
				ResultSet results = qe.execSelect();
				//For each person
				while (results.hasNext()) 
				{
					
					QuerySolution result = results.next();
					RDFNode person1 = result.get("s");
					double pref1Count=0;
					//Get all preferences for first person
					String prefQueryString = "PREFIX FB:<http://semantic.ege.edu.tr/Ontology/facebookgraphapi#>"
							+ "SELECT ?o WHERE "
							+ "{<"+person1+"> <"+FOAF_NS+"topic_interest> ?o."
							+ " FILTER NOT EXISTS"
							+ 	"{" + 
									"?o rdf:type FB:Page."
							+ 	"}"
							+ "}";
					AGQuery prefSparql = AGQueryFactory.create(prefQueryString);
					QueryExecution prefQE = AGQueryExecutionFactory.create(prefSparql, model);
					ResultSet resultsPref1Check = prefQE.execSelect();
					//If Person has any interest 
					if(resultsPref1Check.hasNext())
					{
						//ResultSet resultsPref = prefQE.execSelect();
						// System.out.format("%s %s %s\n", s, p, o);
						//System.out.println(" { <" + s1 +">  <"+o1+"> }");
						
						//We create a personal similarity feature for all people
						//PersonalSimilarity pSim =  new PersonalSimilarity(s);
						QueryExecution qe2 = AGQueryExecutionFactory.create(sparql, model);
						
						try{
							//Get the other people to calculate similarity
							ResultSet results2 = qe2.execSelect();
							while(results2.hasNext())
							{
								QuerySolution result2 = results2.next();
								RDFNode person2 = result2.get("s");
								//If there is a similarity among two people discard the calculation
								String pageQueryString = "ASK {" + 
										"<http://purl.org/ontology/similarity"+person1+person2+"> "
												+ "<"+method+"> <http://purl.org/ontology/similarity/BasicSimilarityOf"+person1+person2+">}";
								
								AGQuery askSparql = AGQueryFactory.create(pageQueryString);
								QueryExecution pageQE = AGQueryExecutionFactory.create(askSparql, model);
								if(!pageQE.execAsk())
								{
								
									double pref2Count = 0, similarityCount = 0;
									double similarity1Value = 0, similarity2Value = 0;
									
									//Get all preferences for other people
									String prefQueryString2 = "PREFIX FB:<http://semantic.ege.edu.tr/Ontology/facebookgraphapi#>"
											+ "SELECT ?o WHERE "
											+ "	{<"+person2+"> <"+FOAF_NS+"topic_interest> ?o."
											+ " FILTER NOT EXISTS"
											+ 	"{" + 
													"?o rdf:type FB:Page."
											+ 	"}"
											+ "}";
									AGQuery prefSparql2 = AGQueryFactory.create(prefQueryString2);
									QueryExecution prefQE2 = AGQueryExecutionFactory.create(prefSparql2, model);
									ResultSet resultsPref2Check = prefQE2.execSelect();
									//If Person2 has any interest
									if(resultsPref2Check.hasNext())
									{
										//If two people are the same person
										if(person1.toString().equals(person2.toString()))
										{
											//They are the same person value 1 is added
											//Creation of similarity constructs for similarity representation
											/*Resource similarity1Individual = model.createResource("http://purl.org/ontology/similarity/"+person1+person2);
											model.add(similarity1Individual, RDF.type,similarityClass);
											model.add(similarity1Individual,subject,person1);
											model.add(similarity1Individual,object,person2);
											model.add(similarity1Individual,method,basicSimilarity);
											model.add(similarity1Individual,weight,model.createTypedLiteral(new Double(1)));
											
											Resource similarity2Individual = model.createResource("http://purl.org/ontology/similarity/"+person2+person1);
											model.add(similarity2Individual, RDF.type,similarityClass);
											model.add(similarity2Individual,subject,person2);
											model.add(similarity2Individual,object,person1);
											model.add(similarity2Individual,method,basicSimilarity);
											
											model.add(similarity2Individual,weight,model.createTypedLiteral(new Double(1)));*/
											//System.out.println("<" + person1 +"> and <"+person2+"> are "+1+" similar.");
										}else{
											ResultSet resultsPref = prefQE.execSelect();
											pref1Count = 0;
											while(resultsPref.hasNext())
											{
												QuerySolution resultPrefs = resultsPref.next();
												RDFNode o1 = resultPrefs.get("o");
												//This count must be based on Person1 because of personal similarity calculation
												
												pref1Count++;
												ResultSet resultsPref2 = prefQE2.execSelect();
												while(resultsPref2.hasNext())
												{
													QuerySolution resultPrefs2 = resultsPref2.next();
													RDFNode o2 = resultPrefs2.get("o");
													pref2Count++;
													//They have a same preference
													if(o1.toString().equals(o2.toString()))
													{
														//Same Preference
														similarityCount++;
													}
												}
											}
											if(similarityCount!= 0)
											{
												//Creation of similarity constructs for similarity representation
												Resource similarity1Individual = model.createResource("http://purl.org/ontology/similarity/"+person1+person2);
												model.add(similarity1Individual, RDF.type,AssociationClass);
												model.add(similarity1Individual,subject,person1);
												model.add(similarity1Individual,object,person2);
												
												Resource similarity1BasicIndividual = model.createResource("http://purl.org/ontology/similarity/BasicSimilarityOf"+person1+person2);
												model.add(similarity1BasicIndividual, RDF.type, basicSimilarity);
												model.add(similarity1Individual,method,similarity1BasicIndividual);
												
												Resource similarity2Individual = model.createResource("http://purl.org/ontology/similarity/"+person2+person1);
												model.add(similarity2Individual, RDF.type,AssociationClass);
												model.add(similarity2Individual,subject,person2);
												model.add(similarity2Individual,object,person1);
												
												Resource similarity2BasicIndividual = model.createResource("http://purl.org/ontology/similarity/BasicSimilarityOf"+person2+person1);
												model.add(similarity2BasicIndividual, RDF.type, basicSimilarity);
												model.add(similarity2Individual,method,similarity2BasicIndividual);
												
												similarity1Value = similarityCount/pref1Count;
												similarity2Value = similarityCount/pref2Count;
												
												//Preference based similarity value is added.
												model.add(similarity1BasicIndividual,weight,model.createTypedLiteral(new Double(similarity1Value)));
												//System.out.println("<" + person1 +"> and <"+person2+"> are "+similarity1Value+" similar in Basic Similarity..");
												
												model.add(similarity2BasicIndividual,weight,model.createTypedLiteral(new Double(similarity2Value)));
												//System.out.println("<" + person2 +"> and <"+person1+"> are "+similarity2Value+" similar in Basic Similarity..");
											}
										}
										
											
										/*
										double preferenceSimilarity = pSim.getPreferenceSimilarity(s2);
										double socialSimilarity = pSim.getSocialSimilarity(s2);
										double profileSimilarity = pSim.getProfileSimilarity(s2);
										//We are calculating personal similarity as the mean of three similarity metrics.
										double personalSimilarity = (preferenceSimilarity + socialSimilarity + profileSimilarity)/3;
										*/
									}
								}
							}
						}catch(Exception e){
							System.out.println(e.toString());
						}
					}
				}
			} finally {
				qe.close();
			}
		} finally {
			model.close();
		}
		
		return null;

	}
	public SimilarityMatrix calculatePageSimilarity() throws ClassNotFoundException, SQLException
	{
		Property subject = model.getProperty(SIM_NS+"subject");
		Property object = model.getProperty(SIM_NS+"object");
		Property weight = model.getProperty(SIM_NS+"weight");
		Property method = model.getProperty(SIM_NS+"method");
		Resource similarityClass = model.getResource(SIM_NS+"Similarity");
		Resource association = model.getResource(SIM_NS+"Association");
		Resource pageSimilarity = model.createResource(SIM_NS+"PageSimilarity");
		model.add(pageSimilarity,RDF.type,similarityClass);
		
		try {
			//Get all Person
			String queryString = "select ?s (COUNT(?o) as ?preference) WHERE {?s foaf:topic_interest ?o.\n" + 
					"                    						?s rdf:type foaf:Person.\n" + 
					"                                           ?o rdf:type <http://semantic.ege.edu.tr/Ontology/facebookgraphapi#Page>.}\n" + 
					"           \n" + 
					"GROUP BY ?s\n" + 
					"ORDER BY DESC (?preference)\n" + 
					"LIMIT 10";
			AGQuery sparql = AGQueryFactory.create(queryString);
			QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
			try {
				ResultSet results = qe.execSelect();
				//For each person
				while (results.hasNext()) 
				{
					QuerySolution result = results.next();
					RDFNode person1 = result.get("s");
					//double pref1Count=0;
					//Get Page preferences for first person
					String prefQueryString = "SELECT ?o WHERE {<"+person1+"> <"+FOAF_NS+"topic_interest> ?o."
							+ "?o rdf:type <"+FACEBOOKAPI_NS+"Page>.}";
					AGQuery prefSparql = AGQueryFactory.create(prefQueryString);
					QueryExecution prefQE = AGQueryExecutionFactory.create(prefSparql, model);
					ResultSet resultsPref1Check = prefQE.execSelect();
					//If Person has any interest 
					if(resultsPref1Check.hasNext())
					{
						//ResultSet resultsPref = prefQE.execSelect();
						// System.out.format("%s %s %s\n", s, p, o);
						//System.out.println(" { <" + s1 +">  <"+o1+"> }");
						
						//We create a personal similarity feature for all people
						//PersonalSimilarity pSim =  new PersonalSimilarity(s);
						QueryExecution qe2 = AGQueryExecutionFactory.create(sparql, model);
						
						try{
							//Get the other people to calculate similarity
							ResultSet results2 = qe2.execSelect();
							while(results2.hasNext())
							{
								QuerySolution result2 = results2.next();
								RDFNode person2 = result2.get("s");
								double similarityCount = 0;
								double similarity1Value = 0;
								//Get all preferences for other people
								String prefQueryString2 = "SELECT ?o WHERE {<"+person2+"> <"+FOAF_NS+"topic_interest> ?o."
											+ "?o rdf:type <"+FACEBOOKAPI_NS+"Page>.}";
								AGQuery prefSparql2 = AGQueryFactory.create(prefQueryString2);
								QueryExecution prefQE2 = AGQueryExecutionFactory.create(prefSparql2, model);
								ResultSet resultsPref2Check = prefQE2.execSelect();
								//If Person2 has any interest
								if(resultsPref2Check.hasNext())
								{
									//If there is a similarity among two people discard the calculation
									String pageQueryString = "ASK {" + 
											"<http://purl.org/ontology/similarity/PageSimilarityOf"+person1+person2+"> ?p ?o.}";
									
									AGQuery askSparql = AGQueryFactory.create(pageQueryString);
									QueryExecution pageQE = AGQueryExecutionFactory.create(askSparql, model);
									if(!pageQE.execAsk())
									{	
									//If two people are the same person
										if(person1.toString().equals(person2.toString()))
										{
											//They are the same person value 1 is added
											//Creation of similarity constructs for similarity representation
											/*Resource similarity1Individual = model.createResource("http://purl.org/ontology/similarity/"+person1+person2);
											model.add(similarity1Individual, RDF.type,similarityClass);
											model.add(similarity1Individual,subject,person1);
											model.add(similarity1Individual,object,person2);
											model.add(similarity1Individual,method,basicSimilarity);
											model.add(similarity1Individual,weight,model.createTypedLiteral(new Double(1)));
											
											Resource similarity2Individual = model.createResource("http://purl.org/ontology/similarity/"+person2+person1);
											model.add(similarity2Individual, RDF.type,similarityClass);
											model.add(similarity2Individual,subject,person2);
											model.add(similarity2Individual,object,person1);
											model.add(similarity2Individual,method,basicSimilarity);
											
											model.add(similarity2Individual,weight,model.createTypedLiteral(new Double(1)));*/
											//System.out.println("<" + person1 +"> and <"+person2+"> are "+1+" similar.");
										}else{
											ResultSet resultsPref = prefQE.execSelect();
											//pref1Count = 0;
											while(resultsPref.hasNext())
											{
												QuerySolution resultPrefs = resultsPref.next();
												RDFNode o1 = resultPrefs.get("o");
												//This count must be based on Person1 because of personal similarity calculation
												
												//pref1Count++;
												ResultSet resultsPref2 = prefQE2.execSelect();
												while(resultsPref2.hasNext())
												{
													QuerySolution resultPrefs2 = resultsPref2.next();
													RDFNode o2 = resultPrefs2.get("o");
													//They have a same preference
													if(o1.toString().equals(o2.toString()))
													{
														//Same Preference
														similarityCount++;
													}
												}
											}
											if(similarityCount!= 0)
											{
												//Creation of similarity constructs for similarity representation
												Resource similarity1Individual = model.createResource("http://purl.org/ontology/similarity/"+person1+person2);
												model.add(similarity1Individual, RDF.type,association);
												model.add(similarity1Individual,subject,person1);
												model.add(similarity1Individual,object,person2);
												
												Resource similarity1PageIndividual = model.createResource("http://purl.org/ontology/similarity/PageSimilarityOf"+person1+person2);
												model.add(similarity1PageIndividual, RDF.type, pageSimilarity);
												model.add(similarity1Individual,method,similarity1PageIndividual);
												//Preference based similarity value is added.
												model.add(similarity1PageIndividual,weight,model.createTypedLiteral(new Double(similarity1Value)));
												//System.out.println("<" + person1 +"> and <"+person2+"> are "+similarity1Value+" similar in Page Similarity.");
												
												/*
												Resource similarity2Individual = model.createResource("http://purl.org/ontology/similarity/"+person2+person1);
												model.add(similarity2Individual, RDF.type,association);
												model.add(similarity2Individual,subject,person2);
												model.add(similarity2Individual,object,person1);
												
												Resource similarity2PageIndividual = model.createResource("http://purl.org/ontology/similarity/PageSimilarityOf"+person2+person1);
												model.add(similarity2PageIndividual, RDF.type, pageSimilarity);
												model.add(similarity2Individual,method,similarity2PageIndividual);
												
												similarity1Value = similarityCount/pref1Count;
												similarity2Value = similarityCount/pref2Count;
											
												model.add(similarity2PageIndividual,weight,model.createTypedLiteral(new Double(similarity2Value)));
												//System.out.println("<" + person2 +"> and <"+person1+"> are "+similarity2Value+" similar in Page Similarity.");
												
												 */
											}
										}
										
											
										/*
										double preferenceSimilarity = pSim.getPreferenceSimilarity(s2);
										double socialSimilarity = pSim.getSocialSimilarity(s2);
										double profileSimilarity = pSim.getProfileSimilarity(s2);
										//We are calculating personal similarity as the mean of three similarity metrics.
										double personalSimilarity = (preferenceSimilarity + socialSimilarity + profileSimilarity)/3;
										*/
									}
								}
							}
						}catch(Exception e){
							System.out.println(e.toString());
						}
					}
				}
			} finally {
				qe.close();
			}
		} finally {
			model.close();
		}
		
		return null;

	}
	public SimilarityMatrix calculateSimilarity() throws ClassNotFoundException, SQLException
	{
		
		//ArrayList<PersonalSimilarity> similarity = new ArrayList();
		try {
			//Get all Person
			String queryString = "SELECT ?s WHERE {?s rdf:type <"+FOAF_NS+"Person>.}";
			AGQuery sparql = AGQueryFactory.create(queryString);
			QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
			try {
				ResultSet results = qe.execSelect();
				//For each person
				while (results.hasNext()) 
				{
					
					QuerySolution result = results.next();
					RDFNode s1 = result.get("s");
					//Get all preferences
					String prefQueryString = "SELECT ?o WHERE {{<"+s1+"> <"+MY_FOAF_NS+"topic_interest> ?o.}UNION "
							+"{<"+s1+"> <"+FOAF_NS+"topic_interest> ?o.} "
							+ "}";
					AGQuery prefSparql = AGQueryFactory.create(prefQueryString);
					QueryExecution prefQE = AGQueryExecutionFactory.create(prefSparql, model);
					//ResultSet resultsPref = prefQE.execSelect();
					// System.out.format("%s %s %s\n", s, p, o);
					//System.out.println(" { <" + s1 +">  <"+o1+"> }");
					
					//We create a personal similarity feature for all people
					//PersonalSimilarity pSim =  new PersonalSimilarity(s);
					QueryExecution qe2 = AGQueryExecutionFactory.create(sparql, model);
					
					try{
						//Get the other people to calculate similarity
						ResultSet results2 = qe2.execSelect();
						while(results2.hasNext())
						{
							QuerySolution result2 = results2.next();
							RDFNode s2 = result2.get("s");
							
							//Get all preferences for other people
							String prefQueryString2 = "SELECT ?o WHERE {{<"+s2+"> <"+MY_FOAF_NS+"topic_interest> ?o.}UNION "
									+"{<"+s2+"> <"+FOAF_NS+"topic_interest> ?o.} "
									+ "}";
							AGQuery prefSparql2 = AGQueryFactory.create(prefQueryString2);
							QueryExecution prefQE2 = AGQueryExecutionFactory.create(prefSparql2, model);
							
							//If two people are the same person
							if(s1.toString().equals(s2.toString()))
							{
								//They are the same person
								SimilarityPair simP1 = new SimilarityPair(String.valueOf(getURLbyID(s1)),String.valueOf(getURLbyID(s2)),1.0);
								similarityValues.add(simP1);
								String sqlSentence = "INSERT INTO preference_similarity (uid1,uid2,simValue) VALUES ('"+
										simP1.getPerson1().toString()+"','"+simP1.getPerson2().toString()+"',"+simP1.getSimilarityValue()+")";
								st.executeUpdate(sqlSentence);
								out.println("1 row affected");
								System.out.println("<" + s1 +"> and <"+s2+"> are "+simP1.getSimilarityValue()+" similar.");
							}else{
								
								//SELF SIMILARITY : This is where self similarity is calculated based on the demographic properties.
								double selfSimilarity = 0.0;
								double prefCount = 0.0;
								
								//This is where we should calculate the similarity of demographical properties of users. 
								//However there is no demographical properties of users at the moment due to privacy restrictions.
								
								//PREFERENCE SIMILARITY : This is where preference similarity is calculated based on the "topic_interest" property.
								ResultSet resultsPref = prefQE.execSelect();
								while(resultsPref.hasNext())
								{
									QuerySolution resultPrefs = resultsPref.next();
									RDFNode o1 = resultPrefs.get("o");
									//This count must be based on Person1 because of personal similarity calculation
									prefCount++;
									//PreferenceSimilarity must be calculated for each preference so it has to be initialized here.
									double preferenceSimilarity = 0.0;
									double parentSimilarity = 0.0;
									ResultSet resultsPref2 = prefQE2.execSelect();
									while(resultsPref2.hasNext())
									{
										QuerySolution resultPrefs2 = resultsPref2.next();
										RDFNode o2 = resultPrefs2.get("o");
										
										//They have a same preference
										if(o1.toString().equals(o2.toString()))
										{
											//Same Preference
											//This is where similarity calculated
											selfSimilarity = selfSimilarity+1;
											/*
											System.out.println("<" + s1 +"> and <"+s2+"> have self similarity "+selfSimilarity+""
													+ " based on "+o1.toString()+" and "+o2.toString());
											*/
										}else{
											//Get the similarity values based on Cosinus Similarity of two preferences
											double[] cosinusSim = getCosinusSimilarity(o1, o2);
											preferenceSimilarity = cosinusSim[0];
											/*
											out.println("<" + s1 +"> and <"+s2+"> have preference similarity "+selfSimilarity+""
													+ " based on "+o1.toString()+" and "+o2.toString());
											*/	
													
											//PREFERENCE PARENT SIMILARITY
											//Compare the parents
											ResultSet s1Parents = getParents(o1);
											ResultSet s2Parents = getParents(o2);
											if(s1Parents.equals(null)||s2Parents.equals(null))
											{
												//There are no parents or at least one of them is null
												parentSimilarity = 0.0;
												
											}else{
												//Similar ones must be compared with parents and self
												double prefParentSimilarity = 0.0;
												int parentMatchCount = 0;
												while(s1Parents.hasNext())
												{
													//Get the next parent of the first person's preference
													QuerySolution s1ParentsList =  s1Parents.next();
													RDFNode s1Parent = s1ParentsList.get("o");
													//This has to be done here because parent similarity is also personal.
													parentMatchCount++;
													while(s2Parents.hasNext())
													{
														
														//Get the next parent of the second person's preference
														QuerySolution s2ParentsList =  s2Parents.next();
														RDFNode s2Parent = s2ParentsList.get("o");
														//Compare the parents
														if(s1Parent.toString().equals(s2Parent.toString()))
														{
															//Parents are equal
															//This is where similarity calculated
															prefParentSimilarity = prefParentSimilarity+1;
															/*
															System.out.println("<" + s1 +"> and <"+s2+"> have preference parent similarity "+prefParentSimilarity+""
																	+ " based on "+o1.toString()+"with "+s1Parent.toString()+" and "+o2.toString()+" with "+s2Parent.toString());
															*/
														}else{
															//Get the similarity values based on Cosinus Similarity of parents
															double[] cosinusSimParent = getCosinusSimilarity(s1Parent, s2Parent);
															prefParentSimilarity = prefParentSimilarity+cosinusSimParent[0];
															/*
															System.out.println("<" + s1 +"> and <"+s2+"> have preference parent similarity "+prefParentSimilarity+""
																	+ " based on "+o1.toString()+"with "+s1Parent.toString()+" and "+o2.toString()+" with "+s2Parent.toString());
															*/
														}
													}
												}
												
												//This is where parentSimilarity is calculated.
												parentSimilarity = prefParentSimilarity/parentMatchCount;
												
											}
											
											//This is where preference similarity based on preference cosinus and parent similarity values.
											selfSimilarity = (preferenceSimilarity * 0.7 + parentSimilarity * 0.3)/prefCount;	
											out.println("Self Similarity is "+selfSimilarity+"with preference similarity as "+preferenceSimilarity+" and parent similarity as "+parentSimilarity+" with preference count is "+prefCount);
										}
									}
								}
								//Preference based similarity value is added.
								SimilarityPair simP1 = new SimilarityPair(String.valueOf(getURLbyID(s1)),String.valueOf(getURLbyID(s2)),selfSimilarity);
								similarityValues.add(simP1);
								st.executeUpdate("INSERT INTO preference_similarity (uid1,uid2, simValue) VALUES ('"+
										simP1.getPerson1()+"','"+simP1.getPerson2()+"',"+simP1.getSimilarityValue()+")");
								out.println("1 row affected");
								System.out.println("<" + s1 +"> and <"+s2+"> are "+simP1.getSimilarityValue()+" similar.");
							}
							
								
							/*
							double preferenceSimilarity = pSim.getPreferenceSimilarity(s2);
							double socialSimilarity = pSim.getSocialSimilarity(s2);
							double profileSimilarity = pSim.getProfileSimilarity(s2);
							//We are calculating personal similarity as the mean of three similarity metrics.
							double personalSimilarity = (preferenceSimilarity + socialSimilarity + profileSimilarity)/3;
							*/
						}
					}catch(Exception e){
						System.out.println(e.toString());
					}
				}
			} finally {
				qe.close();
			}
		} finally {
			model.close();
		}
		
		return null;

	}
	public SimilarityMatrix calculateSimilarityWithPreCalculation() throws ClassNotFoundException, SQLException
	{
		
		//ArrayList<PersonalSimilarity> similarity = new ArrayList();
		try {
			//Get all Person
			//String queryString = "SELECT ?s WHERE {?s rdf:type <"+FOAF_NS+"Person>.}";
			//Get all Person DESC by preference count
			String queryString = "SELECT ?s (COUNT(?o) as ?preference) WHERE {{?s foaf:topic_interest ?o."
                    +" ?s rdf:type foaf:Person.}"
                    +" UNION{"
                    +" ?s foafnew:topic_interest ?o."
                    +" ?s rdf:type foaf:Person.}}"
                    +" GROUP BY ?s "
                    +" ORDER BY DESC (?preference)";
			AGQuery sparql = AGQueryFactory.create(queryString);
			QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
			try {
				ResultSet results = qe.execSelect();
				//For each person
				while (results.hasNext()) 
				{
					QuerySolution result = results.next();
					RDFNode s1 = result.get("s");
					String firstPerson = s1.toString();
					QueryExecution qe2 = AGQueryExecutionFactory.create(sparql, model);
					
					try{
						//Get the other people to calculate similarity
						ResultSet results2 = qe2.execSelect();
						while(results2.hasNext())
						{
							QuerySolution result2 = results2.next();
							RDFNode s2 = result2.get("s");
							String secondPerson = s2.toString();
							//Check if this is calculated before? preference_similarity
							 java.sql.Statement st2 = db.getCon().createStatement();
							 java.sql.ResultSet similarityValueResultSet = st2.executeQuery("SELECT simValue FROM preference_similarity WHERE uid1='"+
								firstPerson+"' AND uid2='"+secondPerson+"'");
							 if(similarityValueResultSet.next())
							 {
								 //It has been calculated before
								 // Do nothing
							 }else{
								double simValue = calculatePersonalSimilaritySaveOptionWithMeta(firstPerson, secondPerson);
								if(simValue == -1)
								{
									System.out.print("Error in Calculation");
								}else{
									String sqlSentence = "INSERT INTO preference_similarity (uid1,uid2,simValue) VALUES ('"+
										s1.toString()+"','"+s2.toString()+"',"+simValue+")";
									st.executeUpdate(sqlSentence);
								}
							 }
						}
					}catch(Exception e){
						System.out.println(e.toString());
						
					}
				}
			} finally {
				qe.close();
			}
		} finally {
			model.close();
		}
		
		return null;

	}
	/**********************************************************************/
	/* This method is used for getting how two RDFNode similar are based  */
	/* based on Cosinus Similarity of each property as a dimension.       */
	/**********************************************************************/
	@SuppressWarnings("unused")
	private double[] getCosinusSimilarityPersonalCentre(RDFNode s1Parent, RDFNode s2Parent) {
			float vectorMulti = 0;
			double firstPersonVector = 0, secondPersonVector = 0;
			double sim[] = new double[2] ;	
			Resource s1ParentResource = model.getResource(s1Parent.toString());
			Resource s2ParentResource = model.getResource(s2Parent.toString());
			//Get all properties of two resource
			StmtIterator s1ParentProperties = model.listStatements(s1ParentResource, null, (RDFNode) null);
			StmtIterator s2ParentProperties = model.listStatements(s2ParentResource, null, (RDFNode) null);
			//Get the property based central point?
			//Resource centralPoint = getCentralPointwithMostPreference();
			Resource centralPoint = centralPointOfPeopleNetwork;
			if(centralPoint == null)
			{
				System.out.println("There is no central point");
			}
			
			try {
				while (s1ParentProperties.hasNext()) {
					Statement s1ParentProperty = s1ParentProperties.next();
					//Compare with central point
					StmtIterator centralProperties = model.listStatements(centralPoint, null, (RDFNode) null);
					while(centralProperties.hasNext())
					{
						Statement centralProperty = centralProperties.next();
						if(s1ParentProperty.getPredicate().toString().equals(centralProperty.getPredicate().toString())&&(!s1ParentProperty.getPredicate().toString().equals("http://semantic.dakick.com/resource/dakickID")))
						{
							//If matched property is not rdf:subclassOf
							if(!centralProperty.getPredicate().toString().equals("http://www.w3.org/2000/01/rdf-schema#subClassOf"))
							{
							}
							float s = 0;
							if(s1ParentProperty.getObject().toString().equals(centralProperty.getObject().toString()))
							{
								//If they have the same value, their values are one
								s = 1;
							}else{
								//Properties are the same but different values
								//Check the cosinus similarity
								s = stringSim.getSimilarity(s1ParentProperty.getObject().toString(), 
										centralProperty.getObject().toString());		
							}
							s = s*s;
							firstPersonVector += s;
						}
					}
					
					//Compare with seconds' parents
					while(s2ParentProperties.hasNext())
					{
						Statement s2ParentProperty = s2ParentProperties.next();
						//Compare with central point
						StmtIterator centralProperties2 = model.listStatements(centralPoint, null, (RDFNode) null);
						while(centralProperties2.hasNext())
						{
							Statement centralProperty = centralProperties2.next();
							if(s2ParentProperty.getPredicate().toString().equals(centralProperty.getPredicate().toString())&&(!s2ParentProperty.getPredicate().toString().equals("http://semantic.dakick.com/resource/dakickID")))
							{
								//If matched property is not rdf:subclassOf
								if(!centralProperty.getPredicate().toString().equals("http://www.w3.org/2000/01/rdf-schema#subClassOf"))
								{
								}
								float s = 0;
								if(s2ParentProperty.getObject().toString().equals(centralProperty.getObject().toString()))
								{
									//If they have the same value, their values are one
									s = 1;
								}else{
									//Properties are the same but different values
									//Check the cosinus similarity
									s = stringSim.getSimilarity(s2ParentProperty.getObject().toString(), 
											centralProperty.getObject().toString());		
								}
								s = s*s;
								secondPersonVector += s;
							}
						}
						//If they have the same property, values can be compared
						if(s2ParentProperty.getPredicate().toString().equals(s1ParentProperty.getPredicate().toString())&&(!s2ParentProperty.getPredicate().toString().equals("http://semantic.dakick.com/resource/dakickID")))
						{
							//If matched property is not rdf:subclassOf
							if(!s2ParentProperty.getPredicate().toString().equals("http://www.w3.org/2000/01/rdf-schema#subClassOf"))
							{
							}
							float s = 0;
							if(s2ParentProperty.getObject().toString().equals(s1ParentProperty.getObject().toString()))
							{
								//If they have the same value, their values are one
								s = 1;
							}else{
								//Properties are the same but different values
								//Check the cosinus similarity
								s = stringSim.getSimilarity(s2ParentProperty.getObject().toString(), 
										s1ParentProperty.getObject().toString());		
							}
							s = s*s;
							vectorMulti = vectorMulti +s;
						}
					}
				}
				sim[0] = sim[1] = vectorMulti/(Math.sqrt(firstPersonVector)*Math.sqrt(secondPersonVector));
				//sim[0] = (matchedProperty * 0.2 + matchedValue*0.8)/numberOfProperty1;
				//sim[1] = (matchedProperty * 0.2 + matchedValue*0.8)/numberOfProperty2;
			return sim;
		}finally{
			
		}
	}
	/**********************************************************************/
	/* This method is used for getting how two RDFNode similar are based  */
	/* based on Cosinus Similarity of each property as a dimension.       */
	/**********************************************************************/
	private double[] getCosinusSimilarity(RDFNode s1, RDFNode s2) {
			int matchedProperty = 0;
			float vectorMulti = 0;
			double firstPersonVector = 0, secondPersonVector = 0;
			double sim[] = new double[2] ;
			sim[0] = sim[1] = 0.0;
			Resource s1Resource = model.getResource(s1.toString());
			Resource s2Resource = model.getResource(s2.toString());
			//Get all properties of two resource
			StmtIterator s1Properties = model.listStatements(s1Resource, null, (RDFNode) null);
			StmtIterator s2Properties = model.listStatements(s2Resource, null, (RDFNode) null);
			//Get the property based central point?
			//Resource centralPoint = getCentralPointwithMostPreference();
			RDFNode centralPoint = centralPointOfNetwork;
			if(centralPoint == null)
			{
				System.out.println("There is no central point");
			}else{
				while (s1Properties.hasNext()) {
					Statement s1Property = s1Properties.next();
					//Compare with central point
					StmtIterator centralProperties = model.listStatements(model.getResource(centralPoint.toString()), null, (RDFNode) null);
					while(centralProperties.hasNext())
					{
						Statement centralProperty = centralProperties.next();
						//There is an error here!!!
						if(s1Property.getPredicate().toString().equals(centralProperty.getPredicate().toString())
								&&(!s1Property.getPredicate().toString().equals("http://semantic.dakick.com/resource/dakickID"))
									&&(!centralProperty.getPredicate().toString().equals("http://www.w3.org/2000/01/rdf-schema#subClassOf")
											&&(!centralProperty.getPredicate().toString().equals("http://www.w3.org/1999/02/22-rdf-syntax-ns#type")
													&&(!centralProperty.getPredicate().toString().equals("http://www.w3.org/2002/07/owl#sameAs")))))
						{
							float s = 0;
							if(s1Property.getObject().toString().equals(centralProperty.getObject().toString()))
							{
								//If they have the same value, their values are one
								s = 1;
							}else{
								//Properties are the same but different values
								//Check the cosinus similarity
								s = stringSim.getSimilarity(s1Property.getObject().toString(), 
										centralProperty.getObject().toString());		
							}
							//square of any preference matched
							s = s*s;
							//Sum up all squares
							firstPersonVector += s;
						}
					}
					
					//Compare with seconds' parents
					while(s2Properties.hasNext())
					{
						Statement s2Property = s2Properties.next();
						//Compare with central point
						StmtIterator centralProperties2 = model.listStatements(model.getResource(centralPoint.toString()), null, (RDFNode) null);
						while(centralProperties2.hasNext())
						{
							Statement centralProperty = centralProperties2.next();
							if(s2Property.getPredicate().toString().equals(centralProperty.getPredicate().toString())
									&&(!s2Property.getPredicate().toString().equals("http://semantic.dakick.com/resource/dakickID"))
									&&(!centralProperty.getPredicate().toString().equals("http://www.w3.org/1999/02/22-rdf-syntax-ns#type")
											&&(!centralProperty.getPredicate().toString().equals("http://www.w3.org/2000/01/rdf-schema#subClassOf")
													&&(!centralProperty.getPredicate().toString().equals("http://www.w3.org/2002/07/owl#sameAs")))))
							{
								float s = 0;
								if(s2Property.getObject().toString().equals(centralProperty.getObject().toString()))
								{
									//If they have the same value, their values are one
									s = 1;
								}else{
									//Properties are the same but different values
									//Check the cosinus similarity
									s = stringSim.getSimilarity(s2Property.getObject().toString(), 
											centralProperty.getObject().toString());		
								}
								//square of any preference matched
								s = s*s;
								//Sum up all squares
								secondPersonVector += s;
							}
						}
						//If they have the same property and not rdf:subclassOf, values can be compared 
						if(s2Property.getPredicate().toString().equals(s1Property.getPredicate().toString())
								&&(!s2Property.getPredicate().toString().equals("http://semantic.dakick.com/resource/dakickID"))
								&&(!s2Property.getPredicate().toString().equals("http://www.w3.org/2000/01/rdf-schema#subClassOf"))
								&&(!s2Property.getPredicate().toString().equals("http://www.w3.org/1999/02/22-rdf-syntax-ns#type")
										&&(!s2Property.getPredicate().toString().equals("http://www.w3.org/2002/07/owl#sameAs"))))
						{
							matchedProperty++;
							float s = 0;
							if(s2Property.getObject().toString().equals(s1Property.getObject().toString()))
							{
								//If they have the same value, their values are one
								s = 1;
							}else{
								//Properties are the same but different values
								//Check the cosinus similarity
								s = stringSim.getSimilarity(s2Property.getObject().toString(), 
										s1Property.getObject().toString());		
							}
							//square of any preference matched
							s = s*s;
							//Sum up all squares
							vectorMulti = vectorMulti +s;
						}
					}
				}
				//First check if both vector square sums are not zero.
				//Vector is not divided by the number of matchedvalue
				//If there is no matchedProperty, there is no similarity
				double normalizedVectorMulti = vectorMulti / matchedProperty;
				if((vectorMulti == 0.0)||(matchedProperty == 0.0)){
					sim[0]=sim[1] = 0.0;
					return sim;
				}
				if(firstPersonVector != 0.0 && secondPersonVector != 0.0)
					sim[0] = sim[1] = normalizedVectorMulti/(Math.sqrt(firstPersonVector)*Math.sqrt(secondPersonVector));
				//sim[0] = (matchedProperty * 0.2 + matchedValue*0.8)/numberOfProperty1;
				//sim[1] = (matchedProperty * 0.2 + matchedValue*0.8)/numberOfProperty2;
			return sim;
		}
		sim[0] = sim[1] = -1.0;
		return sim;
	}
	public double[] getCosinusSimilarityWithQuery(RDFNode s1, RDFNode s2) {
		System.out.println("Cosinus Similarity Of "+s1+" and "+s2);
		
		int matchedProperty = 0, firstPersonVectorMatch = 0, secondPersonVectorMatch = 0;
		float vectorMulti = 0;
		double firstPersonVector = 0, secondPersonVector = 0;
		double sim[] = new double[2] ;
		sim[0] = sim[1] = 0.0;
		
		//Get the property based central point?
		//Resource centralPoint = getCentralPointwithMostPreference();
		RDFNode centralPoint = centralPointOfNetwork;
		if(centralPoint == null)
		{
			System.out.println("There is no central point");
		}else{
			//Get all similar preferences of S1 and S2 with their values
			String queryString = "PREFIX dakick: <http://semantic.dakick.com/resource/>"
					+ "SELECT ?simProperty ?s1Value ?s2Value\n" + 
					"							WHERE {		<"+s1.toString()+"> ?simProperty ?s1Value.\n" + 
					"                                       <"+centralPoint.toString()+"> ?simProperty ?s2Value.\n" + 
					"                           	FILTER(?simProperty != rdf:type && ?simProperty != rdfs:subclassOf && ?simProperty != dakick:dakickID && ?simProperty != owl:sameAs&& ?simProperty != dakick:followed_by)\n" + 
					"                           }";
			AGQuery sparql = AGQueryFactory.create(queryString);
			QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
			try {
				ResultSet results = qe.execSelect();
				//For each person
				while (results.hasNext()) 
				{
					
					QuerySolution result = results.next();
					RDFNode propertyValue1 = result.get("s1Value");
					RDFNode propertyValue2 = result.get("s2Value");
					
					firstPersonVectorMatch++;
					float sSquare = 0, s=0;
					if(propertyValue1.toString().equals(propertyValue2.toString()))
					{
						//If they have the same value, their values are one
						s = 1;
					}else{
						//Properties are the same but different values
						//Check the cosinus similarity
						s = stringSim.getSimilarity(propertyValue1.toString(),propertyValue2.toString());		
					}
					//square of any preference matched
					sSquare = s*s;
					if(!Float.isNaN(sSquare))
					{
						//Sum up all squares
						firstPersonVector += sSquare;
					}
				}
				
			}catch(Exception ex)
			{
				System.out.println(ex.toString());	
			}
			//Get all similar preferences of S1 and S2 with their values
			String queryString2 = "PREFIX dakick: <http://semantic.dakick.com/resource/>"
					+ "SELECT ?simProperty ?s1Value ?s2Value\n" + 
					"							WHERE {		<"+s2.toString()+"> ?simProperty ?s1Value.\n" + 
					"                                       <"+centralPoint.toString()+"> ?simProperty ?s2Value.\n" + 
					"                           	FILTER(?simProperty != rdf:type && ?simProperty != rdfs:subclassOf && ?simProperty != dakick:dakickID && ?simProperty != owl:sameAs&& ?simProperty != dakick:followed_by)\n" + 
					"                           }";
			AGQuery sparql2 = AGQueryFactory.create(queryString2);
			QueryExecution qe2 = AGQueryExecutionFactory.create(sparql2, model);
			try {
				ResultSet results = qe2.execSelect();
				//For each person
				while (results.hasNext()) 
				{
					
					QuerySolution result = results.next();
					RDFNode propertyValue1 = result.get("s1Value");
					RDFNode propertyValue2 = result.get("s2Value");
					secondPersonVectorMatch++;
					float s = 0,sSquare = 0;
					if(propertyValue1.toString().equals(propertyValue2.toString()))
					{
						//If they have the same value, their values are one
						s = 1;
					}else{
						//Properties are the same but different values
						//Check the cosinus similarity
						s = stringSim.getSimilarity(propertyValue1.toString(),propertyValue2.toString());		
					}
					//square of any preference matched
					sSquare = s*s;
					if(!Float.isNaN(sSquare))
					{
						//Sum up all squares
						secondPersonVector += sSquare;
					}
				}
				
			}catch(Exception ex)
			{
				System.out.println(ex.toString());	
			}	
			//Get all similar preferences of S1 and S2 with their values
			String queryString3 = "PREFIX dakick: <http://semantic.dakick.com/resource/>"
					+ "SELECT ?simProperty ?s1Value ?s2Value\n" + 
					"							WHERE {		<"+s1.toString()+"> ?simProperty ?s1Value.\n" + 
					"                                       <"+s2.toString()+"> ?simProperty ?s2Value.\n" + 
					"                           	FILTER(?simProperty != rdf:type && ?simProperty != rdfs:subclassOf && ?simProperty != dakick:dakickID && ?simProperty != owl:sameAs&& ?simProperty != dakick:followed_by)\n" + 
					"                           }";
			AGQuery sparql3 = AGQueryFactory.create(queryString3);
			QueryExecution qe3 = AGQueryExecutionFactory.create(sparql3, model);
			try {
				ResultSet results = qe3.execSelect();
				//For each person
				while (results.hasNext()) 
				{
					
					QuerySolution result = results.next();
					RDFNode propertyValue1 = result.get("s1Value");
					RDFNode propertyValue2 = result.get("s2Value");
					
					matchedProperty++;
					float s = 0,sSquare = 0;
					if(propertyValue1.toString().equals(propertyValue2.toString()))
					{
						//If they have the same value, their values are one
						s = 1;
					}else{
						//Properties are the same but different values
						//Check the cosinus similarity
						s = stringSim.getSimilarity(propertyValue1.toString(),propertyValue2.toString());		
					}
					//square of any preference matched
					sSquare = s*s;
					if(!Float.isNaN(sSquare))
					{
						//Sum up all squares
						vectorMulti += sSquare;
					}
				}
				
			}catch(Exception ex)
			{
				System.out.println(ex.toString());	
			}

			//First check if both vector square sums are not zero.
			//Vector is not divided by the number of matchedvalue
			//If there is no matchedProperty, there is no similarity
			double normalizedVectorMulti = Math.sqrt(vectorMulti)/ matchedProperty;
			if((vectorMulti == 0.0)||(matchedProperty == 0.0))
			{
				sim[0]=sim[1] = 0.0;
				return sim;
			}
			if(firstPersonVector != 0.0 && secondPersonVector != 0.0)
			{
				double secondVectorValue = Math.sqrt(secondPersonVector)/secondPersonVectorMatch;
				double firstVectorValue = Math.sqrt(firstPersonVector)/firstPersonVectorMatch;
				sim[0] = sim[1] = normalizedVectorMulti/(firstVectorValue/secondVectorValue);
			}
			return sim;
	}
	sim[0] = sim[1] = -1.0;
	return sim;
}
	public double[] getCosinusSimilarityWithQueryDotProduct(RDFNode s1, RDFNode s2) {
		int matchedProperty = 0, firstPersonVectorMatch = 0, secondPersonVectorMatch = 0;
		float vectorMulti = 0;
		double firstPersonVector = 0, secondPersonVector = 0;
		double sim[] = new double[2] ;
		sim[0] = sim[1] = 0.0;
		
		//Get the property based central point?
		//Resource centralPoint = getCentralPointwithMostPreference();
		RDFNode centralPoint = centralPointOfNetwork;
		if(centralPoint == null)
		{
			System.out.println("There is no central point");
		}else{
			//Get all similar preferences of S1 and S2 with their values
			String queryString = "PREFIX dakick: <http://semantic.dakick.com/resource/>"
					+ "SELECT ?simProperty ?s1Value ?s2Value\n" + 
					"							WHERE {		<"+s1.toString()+"> ?simProperty ?s1Value.\n" + 
					"                                       <"+centralPoint.toString()+"> ?simProperty ?s2Value.\n" + 
					"                           	FILTER(?simProperty != rdf:type && ?simProperty != rdfs:subclassOf && ?simProperty != dakick:dakickID && ?simProperty != owl:sameAs)\n" + 
					"                           }";
			AGQuery sparql = AGQueryFactory.create(queryString);
			QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
			try {
				ResultSet results = qe.execSelect();
				//For each person
				while (results.hasNext()) 
				{
					
					QuerySolution result = results.next();
					RDFNode propertyValue1 = result.get("s1Value");
					RDFNode propertyValue2 = result.get("s2Value");
					
					firstPersonVectorMatch++;
					float sSquare = 0, s=0;
					if(propertyValue1.toString().equals(propertyValue2.toString()))
					{
						//If they have the same value, their values are one
						s = 1;
					}else{
						//Properties are the same but different values
						//Check the cosinus similarity
						s = stringSim.getSimilarity(propertyValue1.toString(),propertyValue2.toString());		
					}
					//square of any preference matched
					sSquare = s*s;
					if(!Float.isNaN(sSquare))
					{
						//Sum up all squares
						firstPersonVector += sSquare;
					}
				}
				
			}catch(Exception ex)
			{
				System.out.println(ex.toString());	
			}
			//Get all similar preferences of S1 and S2 with their values
			String queryString2 = "PREFIX dakick: <http://semantic.dakick.com/resource/>"
					+ "SELECT ?simProperty ?s1Value ?s2Value\n" + 
					"							WHERE {		<"+s2.toString()+"> ?simProperty ?s1Value.\n" + 
					"                                       <"+centralPoint.toString()+"> ?simProperty ?s2Value.\n" + 
					"                           	FILTER(?simProperty != rdf:type && ?simProperty != rdfs:subclassOf && ?simProperty != dakick:dakickID && ?simProperty != owl:sameAs)\n" + 
					"                           }";
			AGQuery sparql2 = AGQueryFactory.create(queryString2);
			QueryExecution qe2 = AGQueryExecutionFactory.create(sparql2, model);
			try {
				ResultSet results = qe2.execSelect();
				//For each person
				while (results.hasNext()) 
				{
					
					QuerySolution result = results.next();
					RDFNode propertyValue1 = result.get("s1Value");
					RDFNode propertyValue2 = result.get("s2Value");
					secondPersonVectorMatch++;
					float s = 0,sSquare = 0;
					if(propertyValue1.toString().equals(propertyValue2.toString()))
					{
						//If they have the same value, their values are one
						s = 1;
					}else{
						//Properties are the same but different values
						//Check the cosinus similarity
						s = stringSim.getSimilarity(propertyValue1.toString(),propertyValue2.toString());		
					}
					//square of any preference matched
					sSquare = s*s;
					if(!Float.isNaN(sSquare))
					{
						//Sum up all squares
						secondPersonVector += sSquare;
					}
				}
				
			}catch(Exception ex)
			{
				System.out.println(ex.toString());	
			}	
			//Get all similar preferences of S1 and S2 with their values
			String queryString3 = "PREFIX dakick: <http://semantic.dakick.com/resource/>"
					+ "SELECT ?simProperty ?s1Value ?s2Value\n" + 
					"							WHERE {		<"+s1.toString()+"> ?simProperty ?s1Value.\n" + 
					"                                       <"+s2.toString()+"> ?simProperty ?s2Value.\n" + 
					"                           	FILTER(?simProperty != rdf:type && ?simProperty != rdfs:subclassOf && ?simProperty != dakick:dakickID && ?simProperty != owl:sameAs)\n" + 
					"                           }";
			AGQuery sparql3 = AGQueryFactory.create(queryString3);
			QueryExecution qe3 = AGQueryExecutionFactory.create(sparql3, model);
			try {
				ResultSet results = qe3.execSelect();
				//For each person
				while (results.hasNext()) 
				{
					
					QuerySolution result = results.next();
					RDFNode propertyValue1 = result.get("s1Value");
					RDFNode propertyValue2 = result.get("s2Value");
					
					matchedProperty++;
					float s = 0,sSquare = 0;
					if(propertyValue1.toString().equals(propertyValue2.toString()))
					{
						//If they have the same value, their values are one
						s = 1;
					}else{
						//Properties are the same but different values
						//Check the cosinus similarity
						s = stringSim.getSimilarity(propertyValue1.toString(),propertyValue2.toString());		
					}
					//square of any preference matched
					sSquare = s*s;
					if(!Float.isNaN(sSquare))
					{
						//Sum up all squares
						vectorMulti += sSquare;
					}
				}
				
			}catch(Exception ex)
			{
				System.out.println(ex.toString());	
			}

			//First check if both vector square sums are not zero.
			//Vector is not divided by the number of matchedvalue
			//If there is no matchedProperty, there is no similarity
			double normalizedVectorMulti = vectorMulti/ matchedProperty;
			if((vectorMulti == 0.0)||(matchedProperty == 0.0))
			{
				sim[0]=sim[1] = 0.0;
				return sim;
			}
			if(firstPersonVector != 0.0 && secondPersonVector != 0.0)
				sim[0] = sim[1] = normalizedVectorMulti/(Math.sqrt(firstPersonVector)/Math.sqrt(secondPersonVector));
			return sim;
	}
	sim[0] = sim[1] = -1.0;
	return sim;
}
	/**********************************************************************/
	/* This method is used for getting how two RDFNode similar are based  */
	/* based on Pearson Correlation of each property as a dimension.       */
	/**********************************************************************/
	private double[] getPearsonCorrelationSimilarity(RDFNode s1, RDFNode s2) {
			int firstPersonProperties = 0, secondPersonProperties = 0;
			double r = 0.0,comparisonVector= 0.0,firstPersonVector=0.0,secondPersonVector=0.0;
			double firstPersonsSum = 0, secondPersonsSum = 0, meanFirstPerson = 0, meanSecondPerson = 0;
			double sim[] = new double[2] ;
			sim[0] = sim[1] = 0.0;
			Resource s1Resource = model.getResource(s1.toString());
			Resource s2Resource = model.getResource(s2.toString());
			//Get all properties of two resource
			StmtIterator s1Properties = model.listStatements(s1Resource, null, (RDFNode) null);
			StmtIterator s2Properties = model.listStatements(s2Resource, null, (RDFNode) null);
			//Get the property based central point?
			//Resource centralPoint = getCentralPointwithMostPreference();
			RDFNode centralPoint = centralPointOfNetwork;
			if(centralPoint == null)
			{
				System.out.println("There is no central point");
			}else{
				//First we need to calculate the mean of each subject's properties respect to central point
				while (s1Properties.hasNext()) {
					Statement s1Property = s1Properties.next();
					//Compare with central point
					StmtIterator centralProperties = model.listStatements(model.getResource(centralPoint.toString()), null, (RDFNode) null);
					while(centralProperties.hasNext())
					{
						Statement centralProperty = centralProperties.next();
						//There is an error here!!!
						if(s1Property.getPredicate().toString().equals(centralProperty.getPredicate().toString())
								&&(!s1Property.getPredicate().toString().equals("http://semantic.dakick.com/resource/dakickID"))
									&&(!centralProperty.getPredicate().toString().equals("http://www.w3.org/2000/01/rdf-schema#subClassOf")
											&&(!centralProperty.getPredicate().toString().equals("http://www.w3.org/1999/02/22-rdf-syntax-ns#type")
													&&(!centralProperty.getPredicate().toString().equals("http://www.w3.org/2002/07/owl#sameAs")))))
						{
							float s = 0;
							if(s1Property.getObject().toString().equals(centralProperty.getObject().toString()))
							{
								//If they have the same value, their values are one
								s = 1;
							}else{
								//Properties are the same but different values
								//Check the cosinus similarity of values
								s = stringSim.getSimilarity(s1Property.getObject().toString(), 
										centralProperty.getObject().toString());		
							}
							
							firstPersonProperties++;
							//Sum up all squares
							firstPersonsSum += s;
						}
					}
				}
					
				//Compare central point with seconds' properties for mean calculation
				while(s2Properties.hasNext())
				{
					Statement s2Property = s2Properties.next();
					//Compare with central point
					StmtIterator centralProperties2 = model.listStatements(model.getResource(centralPoint.toString()), null, (RDFNode) null);
					while(centralProperties2.hasNext())
					{
						Statement centralProperty = centralProperties2.next();
						if(s2Property.getPredicate().toString().equals(centralProperty.getPredicate().toString())
								&&(!s2Property.getPredicate().toString().equals("http://semantic.dakick.com/resource/dakickID"))
								&&(!centralProperty.getPredicate().toString().equals("http://www.w3.org/1999/02/22-rdf-syntax-ns#type")
										&&(!centralProperty.getPredicate().toString().equals("http://www.w3.org/2000/01/rdf-schema#subClassOf")
												&&(!centralProperty.getPredicate().toString().equals("http://www.w3.org/2002/07/owl#sameAs")))))
						{
							float s = 0;
							if(s2Property.getObject().toString().equals(centralProperty.getObject().toString()))
							{
								//If they have the same value, their values are one
								s = 1;
							}else{
								//Properties are the same but different values
								//Check the cosinus similarity
								s = stringSim.getSimilarity(s2Property.getObject().toString(), 
										centralProperty.getObject().toString());		
							}
							secondPersonProperties++;
							//Sum up all squares
							secondPersonsSum += s;
						}
					}
				}
				//Calculate Mean Values
				meanFirstPerson = firstPersonsSum/firstPersonProperties;
				meanSecondPerson = secondPersonsSum/secondPersonProperties;
				//Calculate Pearson Correlation Values
				StmtIterator s1Properties2 = model.listStatements(s1Resource, null, (RDFNode) null);
				StmtIterator s2Properties2 = model.listStatements(s2Resource, null, (RDFNode) null);
				while (s1Properties2.hasNext()) {
					Statement s1Property = s1Properties2.next();
					//Compare with central point
					StmtIterator centralProperties = model.listStatements(model.getResource(centralPoint.toString()), null, (RDFNode) null);
					while(centralProperties.hasNext())
					{
						Statement centralProperty = centralProperties.next();
						//Compare with Second Person
						while(s2Properties2.hasNext())
						{
							Statement s2Property = s2Properties2.next();
							//All Central, First and Second Person has the same predicate
							if(s1Property.getPredicate().toString().equals(centralProperty.getPredicate().toString())
									&& s2Property.getPredicate().toString().equals(centralProperty.getPredicate().toString()))
							{
								float s11 = 0,s21 = 0;
								if(s1Property.getObject().toString().equals(centralProperty.getObject().toString()))
								{
									//If they have the same value, their values are one
									s11 = 1;
								}else{
									//Properties are the same but different values
									//Check the cosinus similarity
									s11 = stringSim.getSimilarity(s1Property.getObject().toString(), 
											centralProperty.getObject().toString());		
								}
								if(s2Property.getObject().toString().equals(centralProperty.getObject().toString()))
								{
									//If they have the same value, their values are one
									s21 = 1;
								}else{
									//Properties are the same but different values
									//Check the cosinus similarity
									s21 = stringSim.getSimilarity(s1Property.getObject().toString(), 
											centralProperty.getObject().toString());		
								}
								//Calculate Pearson Value Xi-Xmean and Yi-Ymean
								comparisonVector += (s11-meanFirstPerson)*(s21-meanSecondPerson);
								firstPersonVector += (s11-meanFirstPerson)*(s11-meanFirstPerson);
								secondPersonVector += (s21-meanSecondPerson)*(s21-meanSecondPerson);
							}
					}
				}
			}
			//First check if both vector square sums are not zero.
			//Vector is not divided by the number of matchedvalue
			//If there is no matchedProperty, there is no similarity
			if((comparisonVector == 0.0)||(firstPersonVector == 0.0)||(secondPersonVector == 0.0)){
				sim[0]=sim[1] = 0.0;
			}else {
				r = comparisonVector/(Math.sqrt(firstPersonVector)*Math.sqrt(secondPersonVector));
				sim[0] = sim[1] = r;
			}
			return sim;
				
		}
		//No correlation
		sim[0] = sim[1] = -2.0;
		return sim;

	}
	/*******************************************************************
	 * 
	 * This method is used for getting central point of the network. It is
	 * based on the person with the most preference. 
	 */
	private RDFNode getCentralPointwithMostPreference() {
		String queryStringTopicInterest = "SELECT ?centralPreference (COUNT(?centralPreference) as ?centralPreferenceCount) WHERE\n" + 
				"                                {\n" + 
				"                                  ?person foaf:topic_interest ?centralPreference.                \n" + 
				" 						 		}\n" + 
				"						GROUP BY ?centralPreference\n" + 
				"						ORDER BY DESC(?centralPreferenceCount)";
		AGQuery sparql = AGQueryFactory.create(queryStringTopicInterest);
		QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
		try {
			ResultSet results = qe.execSelect();
			if(results.hasNext()) {
				QuerySolution result = results.next();
				return result.get("centralPreference");
			}
			return null;
		}catch(Exception e)
		{
			System.out.println(e.toString());
		}
		return null;
	}
	
	/*******************************************************************
	 * 
	 * This method is used for getting central point of the network. It is
	 * based on the most known person with the same property.
	 */
	@SuppressWarnings("unused")
	private Resource getCentralPointwithProperty(RDFNode property) {
		Resource r = null;
		
		/*String queryStringKnows = "SELECT ?referencedPerson (COUNT(?referencedPerson) as ?referencedPersonCount) WHERE{"
				+ "{ ?referencingPerson <http://semantic.ege.edu.tr/Ontology/foaf_proje.owl/knows> ?referencedPerson."
				+"	 ?referencingPerson <"+property.toString()+"> ?object.	}"
				+ "UNION"
				+ "{ ?referencingPerson foaf:knows ?referencedPerson."
				+ "}"
				+ "}"
				+ "GROUP BY ?referencedPerson"
				+ "ORDER BY DESC(?referencedPersonCount)";
				*/
		
		String queryStringTopicInterest = "SELECT ?referencedTopic (COUNT(?referencedTopic) as ?referencedTopicCount) WHERE{"
                            	+"{"
                                  +"?referencingPerson <http://semantic.ege.edu.tr/Ontology/foaf_proje.owl/topic_interest> ?referencedTopic."
                                +"}"
                                +"UNION"
                                +"{"
                                  +"?referencingPerson foaf:topic_interest ?referencedTopic."                   
 						 		+"}"
                         +"}"
						+"GROUP BY ?referencedTopic"
						+" ORDER BY DESC(?referencedTopicCount)";
		AGQuery sparql = AGQueryFactory.create(queryStringTopicInterest);
		QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
		try {
			ResultSet results = qe.execSelect();
			while (results.hasNext()) {
				r = results.next().getResource("referencedTopic");break;
			}
		}catch(Exception e)
		{
			System.out.println(e.toString());
		}
		return r;
	}
	
	//This is the test method for similarity calculation for two inputs
	public void testSimilarity(String firstPerson, String secondPerson) {
		//ArrayList<PersonalSimilarity> similarity = new ArrayList();
		try {
			//Get all preferences
			String prefQueryString = "SELECT ?o WHERE {{<http://semantic.ege.edu.tr/Ontology/socialike.owl/"+firstPerson+"> <"+MY_FOAF_NS+"topic_interest> ?o.}UNION "
							+"{<http://semantic.ege.edu.tr/Ontology/socialike.owl/"+firstPerson+"> <"+FOAF_NS+"topic_interest> ?o.} "
							+ "}";
			AGQuery prefSparql = AGQueryFactory.create(prefQueryString);
			QueryExecution prefQE = AGQueryExecutionFactory.create(prefSparql, model);
			//ResultSet resultsPref = prefQE.execSelect();
			// System.out.format("%s %s %s\n", s, p, o);
			//System.out.println(" { <" + s1 +">  <"+o1+"> }");
			
			//We create a personal similarity feature for all people
			//PersonalSimilarity pSim =  new PersonalSimilarity(s);
			//Get all preferences for other people
			String prefQueryString2 = "SELECT ?o WHERE {{<http://semantic.ege.edu.tr/Ontology/socialike.owl/"+secondPerson+"> <"+MY_FOAF_NS+"topic_interest> ?o.}UNION "
								+"{<http://semantic.ege.edu.tr/Ontology/socialike.owl/"+secondPerson+"> <"+FOAF_NS+"topic_interest> ?o.} "
								+ "}";
			AGQuery prefSparql2 = AGQueryFactory.create(prefQueryString2);
			QueryExecution prefQE2 = AGQueryExecutionFactory.create(prefSparql2, model);
						
			//If two people are the same person
			if(firstPerson.equals(secondPerson))
			{
				//They are the same person
				SimilarityPair simP1 = new SimilarityPair(firstPerson,secondPerson,1.0);
				similarityValues.add(simP1);
				//String sqlSentence = "INSERT INTO preference_similarity (uid1,uid2,simValue) VALUES ('"+
					//	simP1.getPerson1().toString()+"','"+simP1.getPerson2().toString()+"',"+simP1.getSimilarityValue()+")";
				//st.executeUpdate(sqlSentence);
				out.println("1 row affected");
				System.out.println("<" + firstPerson +"> and <"+secondPerson+"> are "+simP1.getSimilarityValue()+" similar.");
			}else{
							
				//SELF SIMILARITY : This is where self similarity is calculated based on the demographic properties.
				
				double prefCount = 0.0;
				double totalSelfSimilarity = 0.0;
				double selfSimilarity = 0.0;
				
				//This is where we should calculate the similarity of demographical properties of users. 
				//However there is no demographical properties of users at the moment due to privacy restrictions.
				
				//PREFERENCE SIMILARITY : This is where preference similarity is calculated based on the "topic_interest" property.
				ResultSet resultsPref = prefQE.execSelect();
				while(resultsPref.hasNext())
				{
					QuerySolution resultPrefs = resultsPref.next();
					RDFNode o1 = resultPrefs.get("o");
					//System.out.println(firstPerson +" has preference "+o1.toString());
					//This count must be based on Person1 because of personal similarity calculation
					prefCount++;
					//PreferenceSimilarity must be calculated for each preference so it has to be initialized here.
					selfSimilarity = 0.0;
					double onePreferenceSimilarity = 0.0;
					double preferenceSimilarity = 0.0;
					double parentSimilarity = 0.0;
					ResultSet resultsPref2 = prefQE2.execSelect();
					double prefCount2 = 0.0;
					
					
					while(resultsPref2.hasNext())
					{
						
						prefCount2++;
						QuerySolution resultPrefs2 = resultsPref2.next();
						RDFNode o2 = resultPrefs2.get("o");
						//System.out.println(secondPerson +" has preference "+o2.toString());
						
						//They have a same preference
						if(o1.toString().equals(o2.toString()))
						{
							//Same Preference
							//This is where similarity calculated
							selfSimilarity = selfSimilarity+1;
							//System.out.println("Similarity of "+firstPerson +"'s preference"+o1.toString()+" and "+secondPerson+"'s preference "+o2.toString()+" is "+selfSimilarity);
							/*
							System.out.println("<" + s1 +"> and <"+s2+"> have self similarity "+selfSimilarity+""
									+ " based on "+o1.toString()+" and "+o2.toString());
							*/
						}else{
							
							//Get the similarity values based on Cosinus Similarity of two preferences
							double[] cosinusSim = getCosinusSimilarity(o1, o2);
							preferenceSimilarity = cosinusSim[0];
							/*
							out.println("<" + firstPerson +"> and <"+secondPerson+"> have preference similarity "+selfSimilarity+""
									+ " based on "+o1.toString()+" and "+o2.toString());
							*/	
									
							//PREFERENCE PARENT SIMILARITY
							//Compare the parents
							ResultSet s1Parents = getParents(o1);
							ResultSet s2Parents = getParents(o2);
							if(s1Parents.equals(null)||s2Parents.equals(null))
							{
								//There are no parents or at least one of them is null
								parentSimilarity = 0.0;
								System.out.println("There are no meta of preferences");
								
							}else{
								//Similar ones must be compared with parents and self
								double prefParentSimilarity = 0.0;
								int parentMatchCount = 0;
								while(s1Parents.hasNext())
								{
									//Get the next parent of the first person's preference
									QuerySolution s1ParentsList =  s1Parents.next();
									RDFNode s1Parent = s1ParentsList.get("o");
									//This has to be done here because parent similarity is also personal.
									//System.out.println("Meta of "+o1.toString()+" is "+s1Parent.toString());
									parentMatchCount++;
									while(s2Parents.hasNext())
									{
										
										//Get the next parent of the second person's preference
										QuerySolution s2ParentsList =  s2Parents.next();
										RDFNode s2Parent = s2ParentsList.get("o");
										//System.out.println("Meta of "+o2.toString()+" is "+s2Parent.toString());
										//Compare the parents
										if(s1Parent.toString().equals(s2Parent.toString()))
										{
											//Parents are equal
											//This is where similarity calculated
											prefParentSimilarity = prefParentSimilarity+1;
											/*
											System.out.println("<" + s1 +"> and <"+s2+"> have preference parent similarity "+prefParentSimilarity+""
													+ " based on "+o1.toString()+"with "+s1Parent.toString()+" and "+o2.toString()+" with "+s2Parent.toString());
											*/
										}else{
											//Get the similarity values based on Cosinus Similarity of parents
											double[] cosinusSimParent = getCosinusSimilarity(s1Parent, s2Parent);
											prefParentSimilarity = prefParentSimilarity+cosinusSimParent[0];
											/*
											System.out.println("<" + firstPerson +"> and <"+secondPerson+"> have preference parent similarity "+prefParentSimilarity+""
													+ " based on "+o1.toString()+"with "+s1Parent.toString()+" and "+o2.toString()+" with "+s2Parent.toString());
											*/
										}
									}
								}
								//This is where parentSimilarity is calculated.
								parentSimilarity = prefParentSimilarity/parentMatchCount;
								//System.out.println("metaSimilarity is "+parentSimilarity);	
							}
							//This is where preference similarity based on preference cosinus and parent similarity values.
							onePreferenceSimilarity += (preferenceSimilarity * 0.7 + parentSimilarity * 0.3);	
							//out.println("Similarity between "+o1.toString()+" and "+o2.toString()+" is "+onePreferenceSimilarity+" with preference similarity as "+preferenceSimilarity+" and parent similarity as "+parentSimilarity+" with preference count is "+prefCount2+" for preference "+prefCount);
						}
					}
					selfSimilarity += onePreferenceSimilarity/prefCount2; 
					
				}
				totalSelfSimilarity = selfSimilarity/prefCount; 
				//Preference based similarity value is added.
				SimilarityPair simP1 = new SimilarityPair(firstPerson,secondPerson,totalSelfSimilarity);
				similarityValues.add(simP1);
				//st.executeUpdate("INSERT INTO preference_similarity (uid1,uid2, simValue) VALUES ('"+
					//	simP1.getPerson1()+"','"+simP1.getPerson2()+"',"+simP1.getSimilarityValue()+")");
				//out.println("1 row affected");
				System.out.println("<" + firstPerson +"> and <"+secondPerson+"> are "+simP1.getSimilarityValue()+" similar.");
			}
				
					
				/*
				double preferenceSimilarity = pSim.getPreferenceSimilarity(s2);
				double socialSimilarity = pSim.getSocialSimilarity(s2);
				double profileSimilarity = pSim.getProfileSimilarity(s2);
				//We are calculating personal similarity as the mean of three similarity metrics.
				double personalSimilarity = (preferenceSimilarity + socialSimilarity + profileSimilarity)/3;
				*/
			
			}catch(Exception e){
				System.out.println(e.toString());
				
		}

	}
	//This is the test method for similarity calculation for two inputs
	public void testSimilaritySaveOption(String firstPerson, String secondPerson) {
			//ArrayList<PersonalSimilarity> similarity = new ArrayList();
			try {
				//Get all preferences
				String prefQueryString = "SELECT ?o WHERE {{<http://semantic.ege.edu.tr/Ontology/socialike.owl/"+firstPerson+"> <"+MY_FOAF_NS+"topic_interest> ?o.}UNION "
								+"{<http://semantic.ege.edu.tr/Ontology/socialike.owl/"+firstPerson+"> <"+FOAF_NS+"topic_interest> ?o.} "
								+ "}";
				AGQuery prefSparql = AGQueryFactory.create(prefQueryString);
				QueryExecution prefQE = AGQueryExecutionFactory.create(prefSparql, model);
				//ResultSet resultsPref = prefQE.execSelect();
				// System.out.format("%s %s %s\n", s, p, o);
				//System.out.println(" { <" + s1 +">  <"+o1+"> }");
				
				//We create a personal similarity feature for all people
				//PersonalSimilarity pSim =  new PersonalSimilarity(s);
				//Get all preferences for other people
				String prefQueryString2 = "SELECT ?o WHERE {{<http://semantic.ege.edu.tr/Ontology/socialike.owl/"+secondPerson+"> <"+MY_FOAF_NS+"topic_interest> ?o.}UNION "
									+"{<http://semantic.ege.edu.tr/Ontology/socialike.owl/"+secondPerson+"> <"+FOAF_NS+"topic_interest> ?o.} "
									+ "}";
				AGQuery prefSparql2 = AGQueryFactory.create(prefQueryString2);
				QueryExecution prefQE2 = AGQueryExecutionFactory.create(prefSparql2, model);
							
				//If two people are the same person
				if(firstPerson.equals(secondPerson))
				{
					//They are the same person
					SimilarityPair simP1 = new SimilarityPair(firstPerson,secondPerson,1.0);
					similarityValues.add(simP1);
					//String sqlSentence = "INSERT INTO preference_similarity (uid1,uid2,simValue) VALUES ('"+
						//	simP1.getPerson1().toString()+"','"+simP1.getPerson2().toString()+"',"+simP1.getSimilarityValue()+")";
					//st.executeUpdate(sqlSentence);
					out.println("1 row affected");
					System.out.println("<" + firstPerson +"> and <"+secondPerson+"> are "+simP1.getSimilarityValue()+" similar.");
				}else{
								
					//SELF SIMILARITY : This is where self similarity is calculated based on the demographic properties.
					double selfSimilarity = 0.0;
					double prefCount = 0.0;
					
					//This is where we should calculate the similarity of demographical properties of users. 
					//However there is no demographical properties of users at the moment due to privacy restrictions.
					
					//PREFERENCE SIMILARITY : This is where preference similarity is calculated based on the "topic_interest" property.
					ResultSet resultsPref = prefQE.execSelect();
					while(resultsPref.hasNext())
					{
						QuerySolution resultPrefs = resultsPref.next();
						RDFNode o1 = resultPrefs.get("o");
						//This count must be based on Person1 because of personal similarity calculation
						prefCount++;
						//PreferenceSimilarity must be calculated for each preference so it has to be initialized here.
						double onePreferenceSimilarity = 0.0;
						double preferenceSimilarity = 0.0;
						double parentSimilarity = 0.0;
						ResultSet resultsPref2 = prefQE2.execSelect();
						double prefCount2 = 0.0;
						while(resultsPref2.hasNext())
						{
							
							prefCount2++;
							QuerySolution resultPrefs2 = resultsPref2.next();
							RDFNode o2 = resultPrefs2.get("o");
							//Check if this is calculated before? preferencesimilarityvalues
							 java.sql.Statement st2 = db.getCon().createStatement();
							 java.sql.ResultSet similarityValueResultSet = st2.executeQuery("SELECT similarityValue FROM preferencesimilarityvalues WHERE preference1URI='"+
								o1.toString()+"' AND preference2URI='"+o2.toString()+"'");
							 if(similarityValueResultSet.next())
							 {
								 //It has been calculated before
								 Double simValue = similarityValueResultSet.getDouble("similarityValue");
								 onePreferenceSimilarity += simValue;
							 }else{
									//They have a same preference
									if(o1.toString().equals(o2.toString()))
									{
										//Same Preference
										//This is where similarity calculated
										selfSimilarity = selfSimilarity+1;
										/*
										System.out.println("<" + s1 +"> and <"+s2+"> have self similarity "+selfSimilarity+""
												+ " based on "+o1.toString()+" and "+o2.toString());
										*/
									}else{
										//Get the similarity values based on Cosinus Similarity of two preferences
										double[] cosinusSim = getCosinusSimilarity(o1, o2);
										preferenceSimilarity = cosinusSim[0];
										/*
										out.println("<" + s1 +"> and <"+s2+"> have preference similarity "+selfSimilarity+""
												+ " based on "+o1.toString()+" and "+o2.toString());
										*/	
												
										//PREFERENCE PARENT SIMILARITY
										//Compare the parents
										ResultSet s1Parents = getParents(o1);
										ResultSet s2Parents = getParents(o2);
										if(s1Parents.equals(null)||s2Parents.equals(null))
										{
											//There are no parents or at least one of them is null
											parentSimilarity = 0.0;
											
										}else{
											//Similar ones must be compared with parents and self
											double prefParentSimilarity = 0.0;
											int parentMatchCount = 0;
											while(s1Parents.hasNext())
											{
												//Get the next parent of the first person's preference
												QuerySolution s1ParentsList =  s1Parents.next();
												RDFNode s1Parent = s1ParentsList.get("o");
												//This has to be done here because parent similarity is also personal.
												parentMatchCount++;
												while(s2Parents.hasNext())
												{
													
													//Get the next parent of the second person's preference
													QuerySolution s2ParentsList =  s2Parents.next();
													RDFNode s2Parent = s2ParentsList.get("o");
													//Compare the parents
													if(s1Parent.toString().equals(s2Parent.toString()))
													{
														//Parents are equal
														//This is where similarity calculated
														prefParentSimilarity = prefParentSimilarity+1;
														/*
														System.out.println("<" + s1 +"> and <"+s2+"> have preference parent similarity "+prefParentSimilarity+""
																+ " based on "+o1.toString()+"with "+s1Parent.toString()+" and "+o2.toString()+" with "+s2Parent.toString());
														*/
													}else{
														//Get the similarity values based on Cosinus Similarity of parents
														double[] cosinusSimParent = getCosinusSimilarity(s1Parent, s2Parent);
														prefParentSimilarity = prefParentSimilarity+cosinusSimParent[0];
														/*
														System.out.println("<" + s1 +"> and <"+s2+"> have preference parent similarity "+prefParentSimilarity+""
																+ " based on "+o1.toString()+"with "+s1Parent.toString()+" and "+o2.toString()+" with "+s2Parent.toString());
														*/
													}
												}
											}
											
											//This is where parentSimilarity is calculated.
											parentSimilarity = prefParentSimilarity/parentMatchCount;
											
										}
										
										//This is where preference similarity based on preference cosinus and parent similarity values.
										double otherPreferenceSimilarity = (preferenceSimilarity * 0.7 + parentSimilarity * 0.3);
										onePreferenceSimilarity += (preferenceSimilarity * 0.7 + parentSimilarity * 0.3);	
										out.println("Similarity between "+o1.toString()+" and "+o2.toString()+" is "+onePreferenceSimilarity+"with preference similarity as "+preferenceSimilarity+" and parent similarity as "+parentSimilarity+" with preference count is "+prefCount2+" for preference "+prefCount);
										java.sql.Statement st3 = db.getCon().createStatement();
										st3.executeUpdate("INSERT INTO preferencesimilarityvalues (preference1URI, preference2URI, similarityValue) VALUES ('"+
													o1.toString()+"','"+o2.toString()+"',"+otherPreferenceSimilarity+")");
											//out.println("1 row affected") 
									}
							 }
						}
						selfSimilarity += onePreferenceSimilarity/prefCount2; 
						out.println("Total Similarity for "+o1.toString()+" is "+selfSimilarity+" with preference count is "+prefCount);
					}
					selfSimilarity /= prefCount; 
					//Preference based similarity value is added.
					SimilarityPair simP1 = new SimilarityPair(firstPerson,secondPerson,selfSimilarity);
					similarityValues.add(simP1);
					//st.executeUpdate("INSERT INTO preference_similarity (uid1,uid2, simValue) VALUES ('"+
						//	simP1.getPerson1()+"','"+simP1.getPerson2()+"',"+simP1.getSimilarityValue()+")");
					//out.println("1 row affected");
					System.out.println("<" + firstPerson +"> and <"+secondPerson+"> are "+simP1.getSimilarityValue()+" similar.");
				}
					
						
					/*
					double preferenceSimilarity = pSim.getPreferenceSimilarity(s2);
					double socialSimilarity = pSim.getSocialSimilarity(s2);
					double profileSimilarity = pSim.getProfileSimilarity(s2);
					//We are calculating personal similarity as the mean of three similarity metrics.
					double personalSimilarity = (preferenceSimilarity + socialSimilarity + profileSimilarity)/3;
					*/
				
				}catch(Exception e){
					System.out.println(e.toString());
					
			}

		}
	//This is the test method for similarity calculation for two inputs by saving preference and meta preference similarities
	public void testSimilaritySaveOptionWithMeta(String firstPerson, String secondPerson) {
					//ArrayList<PersonalSimilarity> similarity = new ArrayList();
					try {
						//Get all preferences
						String prefQueryString = "SELECT ?o WHERE {{<http://semantic.ege.edu.tr/Ontology/socialike.owl/"+firstPerson+"> <"+MY_FOAF_NS+"topic_interest> ?o.}UNION "
										+"{<http://semantic.ege.edu.tr/Ontology/socialike.owl/"+firstPerson+"> <"+FOAF_NS+"topic_interest> ?o.} "
										+ "}";
						AGQuery prefSparql = AGQueryFactory.create(prefQueryString);
						QueryExecution prefQE = AGQueryExecutionFactory.create(prefSparql, model);
						//ResultSet resultsPref = prefQE.execSelect();
						// System.out.format("%s %s %s\n", s, p, o);
						//System.out.println(" { <" + s1 +">  <"+o1+"> }");
						
						//We create a personal similarity feature for all people
						//PersonalSimilarity pSim =  new PersonalSimilarity(s);
						//Get all preferences for other people
						String prefQueryString2 = "SELECT ?o WHERE {{<http://semantic.ege.edu.tr/Ontology/socialike.owl/"+secondPerson+"> <"+MY_FOAF_NS+"topic_interest> ?o.}UNION "
											+"{<http://semantic.ege.edu.tr/Ontology/socialike.owl/"+secondPerson+"> <"+FOAF_NS+"topic_interest> ?o.} "
											+ "}";
						AGQuery prefSparql2 = AGQueryFactory.create(prefQueryString2);
						QueryExecution prefQE2 = AGQueryExecutionFactory.create(prefSparql2, model);
									
						//If two people are the same person
						if(firstPerson.equals(secondPerson))
						{
							//They are the same person
							SimilarityPair simP1 = new SimilarityPair(firstPerson,secondPerson,1.0);
							similarityValues.add(simP1);
							//String sqlSentence = "INSERT INTO preference_similarity (uid1,uid2,simValue) VALUES ('"+
								//	simP1.getPerson1().toString()+"','"+simP1.getPerson2().toString()+"',"+simP1.getSimilarityValue()+")";
							//st.executeUpdate(sqlSentence);
							out.println("1 row affected");
							System.out.println("<" + firstPerson +"> and <"+secondPerson+"> are "+simP1.getSimilarityValue()+" similar.");
						}else{
										
							//SELF SIMILARITY : This is where self similarity is calculated based on the demographic properties.
							double selfSimilarity = 0.0;
							double prefCount = 0.0;
							double prefCount2 = 0.0;
							
							//This is where we should calculate the similarity of demographical properties of users. 
							//However there is no demographical properties of users at the moment due to privacy restrictions.
							
							//PREFERENCE SIMILARITY : This is where preference similarity is calculated based on the "topic_interest" property.
							ResultSet resultsPref = prefQE.execSelect();
							while(resultsPref.hasNext())
							{
								QuerySolution resultPrefs = resultsPref.next();
								RDFNode o1 = resultPrefs.get("o");
								//This count must be based on Person1 because of personal similarity calculation
								prefCount++;
								//PreferenceSimilarity must be calculated for each preference so it has to be initialized here.
								double onePreferenceSimilarity = 0.0;
								double preferenceSimilarity = 0.0;
								double parentSimilarity = 0.0;
								ResultSet resultsPref2 = prefQE2.execSelect();
								
								while(resultsPref2.hasNext())
								{
									
									prefCount2++;
									QuerySolution resultPrefs2 = resultsPref2.next();
									RDFNode o2 = resultPrefs2.get("o");
									//Check if this is calculated before? preferencesimilarityvalues
									 java.sql.Statement st2 = db.getCon().createStatement();
									 java.sql.ResultSet similarityValueResultSet = st2.executeQuery("SELECT similarityValue FROM preferencesimilarityvalues WHERE preference1URI='"+
										o1.toString()+"' AND preference2URI='"+o2.toString()+"'");
									 if(similarityValueResultSet.next())
									 {
										 //It has been calculated before
										 Double simValue = similarityValueResultSet.getDouble("similarityValue");
										 onePreferenceSimilarity += simValue;
									 }else{
											//They have a same preference
											if(o1.toString().equals(o2.toString()))
											{
												//Same Preference
												//This is where similarity calculated
												selfSimilarity = selfSimilarity+1;
												/*
												System.out.println("<" + s1 +"> and <"+s2+"> have self similarity "+selfSimilarity+""
														+ " based on "+o1.toString()+" and "+o2.toString());
												*/
											}else{
												//Get the similarity values based on Cosinus Similarity of two preferences
												double[] cosinusSim = getCosinusSimilarity(o1, o2);
												preferenceSimilarity = cosinusSim[0];
												/*
												out.println("<" + s1 +"> and <"+s2+"> have preference similarity "+selfSimilarity+""
														+ " based on "+o1.toString()+" and "+o2.toString());
												*/	
														
												//PREFERENCE PARENT SIMILARITY
												//Compare the parents
												ResultSet s1Parents = getParents(o1);
												ResultSet s2Parents = getParents(o2);
												if(s1Parents.equals(null)||s2Parents.equals(null))
												{
													//There are no parents or at least one of them is null
													parentSimilarity = 0.0;
													
												}else{
													//Similar ones must be compared with parents and self
													double prefParentSimilarity = 0.0;
													int parentMatchCount = 0;
													while(s1Parents.hasNext())
													{
														//Get the next parent of the first person's preference
														QuerySolution s1ParentsList =  s1Parents.next();
														RDFNode s1Parent = s1ParentsList.get("o");
														//This has to be done here because parent similarity is also personal.
														parentMatchCount++;
														while(s2Parents.hasNext())
														{
															
															//Get the next parent of the second person's preference
															QuerySolution s2ParentsList =  s2Parents.next();
															RDFNode s2Parent = s2ParentsList.get("o");
															//Check if this is calculated before? metapreferencesimilarityvalues
															java.sql.Statement st3 = db.getCon().createStatement();
															java.sql.ResultSet metasimilarityValueResultSet = st3.executeQuery("SELECT similarityValue FROM metapreferencesimilarityvalues WHERE metapreference1URI='"+
																s1Parent.toString()+"' AND metapreference2URI='"+s2Parent.toString()+"'");
															if(metasimilarityValueResultSet.next())
															{
																 //It has been calculated before
																 Double simValue = metasimilarityValueResultSet.getDouble("similarityValue");
																 prefParentSimilarity += simValue;
															}else{
															 	//Compare the parents
															 	if(s1Parent.toString().equals(s2Parent.toString()))
															 	{
															 		//Parents are equal
															 		//This is where similarity calculated
															 		prefParentSimilarity = prefParentSimilarity+1;
															 		/*
																	System.out.println("<" + s1 +"> and <"+s2+"> have preference parent similarity "+prefParentSimilarity+""
																		+ " based on "+o1.toString()+"with "+s1Parent.toString()+" and "+o2.toString()+" with "+s2Parent.toString());
															 		 */
															 	}else{
															 		//Get the similarity values based on Cosinus Similarity of parents
															 		double[] cosinusSimParent = getCosinusSimilarity(s1Parent, s2Parent);
															 		prefParentSimilarity = prefParentSimilarity+cosinusSimParent[0];
															 		//out.println("Similarity between "+o1.toString()+" and "+o2.toString()+" is "+onePreferenceSimilarity+"with preference similarity as "+preferenceSimilarity+" and parent similarity as "+parentSimilarity+" with preference count is "+prefCount2+" for preference "+prefCount);
															 		java.sql.Statement st4 = db.getCon().createStatement();
															 		st4.executeUpdate("INSERT INTO metapreferencesimilarityvalues (metapreference1URI, metapreference2URI, similarityValue) VALUES ('"+
																			s1Parent.toString()+"','"+s2Parent.toString()+"',"+parentSimilarity+")");
															 		/*
																	System.out.println("<" + s1 +"> and <"+s2+"> have preference parent similarity "+prefParentSimilarity+""
																		+ " based on "+o1.toString()+"with "+s1Parent.toString()+" and "+o2.toString()+" with "+s2Parent.toString());
															 		 */
															 	}
															 }
														}
													}
													
													//This is where parentSimilarity is calculated.
													parentSimilarity = prefParentSimilarity/parentMatchCount;											
													
												}
												
												//This is where preference similarity based on preference cosinus and parent similarity values.
												double otherPreferenceSimilarity = (preferenceSimilarity * 0.7 + parentSimilarity * 0.3);
												onePreferenceSimilarity += (preferenceSimilarity * 0.7 + parentSimilarity * 0.3);	
												out.println("Similarity between "+o1.toString()+" and "+o2.toString()+" is "+onePreferenceSimilarity+"with preference similarity as "+preferenceSimilarity+" and parent similarity as "+parentSimilarity+" with preference count is "+prefCount2+" for preference "+prefCount);
												java.sql.Statement st5 = db.getCon().createStatement();
												st5.executeUpdate("INSERT INTO preferencesimilarityvalues (preference1URI, preference2URI, similarityValue) VALUES ('"+
															o1.toString()+"','"+o2.toString()+"',"+otherPreferenceSimilarity+")");
													//out.println("1 row affected") 
											}
									 }
								}
								selfSimilarity += onePreferenceSimilarity/prefCount2; 
								out.println("Total Similarity for "+o1.toString()+" is "+selfSimilarity+" with preference count is "+prefCount);
							}
							selfSimilarity /= prefCount; 
							//If there is no preference for both of candidates
							if(prefCount == 0 || prefCount2 == 0)
								selfSimilarity = 0.0;
							//Preference based similarity value is added.
							SimilarityPair simP1 = new SimilarityPair(firstPerson,secondPerson,selfSimilarity);
							similarityValues.add(simP1);
							//st.executeUpdate("INSERT INTO preference_similarity (uid1,uid2, simValue) VALUES ('"+
								//	simP1.getPerson1()+"','"+simP1.getPerson2()+"',"+simP1.getSimilarityValue()+")");
							//out.println("1 row affected");
							System.out.println("<" + firstPerson +"> and <"+secondPerson+"> are "+simP1.getSimilarityValue()+" similar.");
						}
							
								
							/*
							double preferenceSimilarity = pSim.getPreferenceSimilarity(s2);
							double socialSimilarity = pSim.getSocialSimilarity(s2);
							double profileSimilarity = pSim.getProfileSimilarity(s2);
							//We are calculating personal similarity as the mean of three similarity metrics.
							double personalSimilarity = (preferenceSimilarity + socialSimilarity + profileSimilarity)/3;
							*/
						
						}catch(Exception e){
							System.out.println(e.toString());
							
					}

				}
	//This is the test method for similarity calculation for two inputs by saving preference and meta preference similarities
	public double calculatePersonalSimilaritySaveOptionWithMeta(String firstPerson, String secondPerson) throws SQLException 
	{
			//Get all preferences
			String prefQueryString = "SELECT ?o WHERE {{<"+firstPerson+"> <"+MY_FOAF_NS+"topic_interest> ?o.}UNION "
							+"{<"+firstPerson+"> <"+FOAF_NS+"topic_interest> ?o.} "
							+ "}";
			AGQuery prefSparql = AGQueryFactory.create(prefQueryString);
			QueryExecution prefQE = AGQueryExecutionFactory.create(prefSparql, model);
			//ResultSet resultsPref = prefQE.execSelect();
			// System.out.format("%s %s %s\n", s, p, o);
			//System.out.println(" { <" + s1 +">  <"+o1+"> }");
			
			//We create a personal similarity feature for all people
			//PersonalSimilarity pSim =  new PersonalSimilarity(s);
			//Get all preferences for other people
			String prefQueryString2 = "SELECT ?o WHERE {{<"+secondPerson+"> <"+MY_FOAF_NS+"topic_interest> ?o.}UNION "
								+"{<"+secondPerson+"> <"+FOAF_NS+"topic_interest> ?o.} "
								+ "}";
			AGQuery prefSparql2 = AGQueryFactory.create(prefQueryString2);
			QueryExecution prefQE2 = AGQueryExecutionFactory.create(prefSparql2, model);
						
			//If two people are the same person
			if(firstPerson.equals(secondPerson))
			{
				//They are the same person
				SimilarityPair simP1 = new SimilarityPair(firstPerson,secondPerson,1.0);
				similarityValues.add(simP1);
				//String sqlSentence = "INSERT INTO preference_similarity (uid1,uid2,simValue) VALUES ('"+
					//	simP1.getPerson1().toString()+"','"+simP1.getPerson2().toString()+"',"+simP1.getSimilarityValue()+")";
				//st.executeUpdate(sqlSentence);
				//out.println("1 row affected");
				//System.out.println("<" + firstPerson +"> and <"+secondPerson+"> are "+simP1.getSimilarityValue()+" similar.");
				return 1.0;
			}
			//SELF SIMILARITY : This is where self similarity is calculated based on the demographic properties.
			double selfSimilarity = 0.0;
			double prefCount = 0.0;
			double totalSelfSimilarity= 0.0;
			
			//This is where we should calculate the similarity of demographical properties of users. 
			//However there is no demographical properties of users at the moment due to privacy restrictions.
			
			//PREFERENCE SIMILARITY : This is where preference similarity is calculated based on the "topic_interest" property.
			ResultSet resultsPref = prefQE.execSelect();
			while(resultsPref.hasNext())
			{
				QuerySolution resultPrefs = resultsPref.next();
				RDFNode o1 = resultPrefs.get("o");
				//This count must be based on Person1 because of personal similarity calculation
				prefCount++;
				//PreferenceSimilarity must be calculated for each preference so it has to be initialized here.
				double onePreferenceSimilarity = 0.0;
				double preferenceSimilarity = 0.0;
				double parentSimilarity = 0.0;
				ResultSet resultsPref2 = prefQE2.execSelect();
				double prefCount2 = 0.0;
				while(resultsPref2.hasNext())
				{
					prefCount2++;
					QuerySolution resultPrefs2 = resultsPref2.next();
					RDFNode o2 = resultPrefs2.get("o");
					//Check if this is calculated before? preferencesimilarityvalues
					java.sql.Statement st2 = db.getCon().createStatement();
					java.sql.ResultSet similarityValueResultSet = st2.executeQuery("SELECT similarityValue FROM preferencesimilarityvalues WHERE preference1URI='"+
						o1.toString()+"' AND preference2URI='"+o2.toString()+"'");
					if(similarityValueResultSet.next())
					{
						 //It has been calculated before
						 Double simValue = similarityValueResultSet.getDouble("similarityValue");
						 //This has not been normalized!!!
						 onePreferenceSimilarity += simValue;
					}else{
							//They have a same preference
							if(o1.toString().equals(o2.toString()))
							{
								//Same Preference
								//This is where similarity calculated
								selfSimilarity = selfSimilarity+1;
								/*
								System.out.println("<" + s1 +"> and <"+s2+"> have self similarity "+selfSimilarity+""
										+ " based on "+o1.toString()+" and "+o2.toString());
								*/
							}else{
								//Get the similarity values based on Cosinus Similarity of two preferences
								double[] cosinusSim = getCosinusSimilarity(o1, o2);
								preferenceSimilarity = cosinusSim[0];
								/*
								out.println("<" + s1 +"> and <"+s2+"> have preference similarity "+selfSimilarity+""
										+ " based on "+o1.toString()+" and "+o2.toString());
								*/	
										
								//PREFERENCE PARENT SIMILARITY
								//Compare the parents
								ResultSet s1Parents = getParents(o1);
								ResultSet s2Parents = getParents(o2);
								if(s1Parents.equals(null)||s2Parents.equals(null))
								{
									//There are no parents or at least one of them is null
									parentSimilarity = 0.0;
									
								}else{
									//Similar ones must be compared with parents and self
									double prefParentSimilarity = 0.0;
									int parentMatchCount = 0;
									while(s1Parents.hasNext())
									{
										//Get the next parent of the first person's preference
										QuerySolution s1ParentsList =  s1Parents.next();
										RDFNode s1Parent = s1ParentsList.get("o");
										//This has to be done here because parent similarity is also personal.
										parentMatchCount++;
										while(s2Parents.hasNext())
										{
											
											//Get the next parent of the second person's preference
											QuerySolution s2ParentsList =  s2Parents.next();
											RDFNode s2Parent = s2ParentsList.get("o");
											//Check if this is calculated before? metapreferencesimilarityvalues
											java.sql.Statement st3 = db.getCon().createStatement();
											try{
												java.sql.ResultSet metasimilarityValueResultSet = st3.executeQuery("SELECT similarityValue FROM metapreferencesimilarityvalues WHERE metapreference1URI='"+
													s1Parent.toString()+"' AND metapreference2URI='"+s2Parent.toString()+"'");
												if(metasimilarityValueResultSet.next())
												{
													 //It has been calculated before
													 Double simValue = metasimilarityValueResultSet.getDouble("similarityValue");
													 prefParentSimilarity += simValue;
												}else{
												 	//Compare the parents
												 	if(s1Parent.toString().equals(s2Parent.toString()))
												 	{
												 		//Parents are equal
												 		//This is where similarity calculated
												 		prefParentSimilarity = prefParentSimilarity+1;
												 		try{
													 		java.sql.Statement st4 = db.getCon().createStatement();
													 		st4.executeUpdate("INSERT INTO metapreferencesimilarityvalues (metapreference1URI, metapreference2URI, similarityValue) VALUES ('"+
																	s1Parent.toString()+"','"+s2Parent.toString()+"',"+1.0+")");
												 		}catch(SQLException se){
															System.out.println("Meta preference sql error"+se.toString());
														}
												 		/*
														System.out.println("<" + s1 +"> and <"+s2+"> have preference parent similarity "+prefParentSimilarity+""
															+ " based on "+o1.toString()+"with "+s1Parent.toString()+" and "+o2.toString()+" with "+s2Parent.toString());
												 		 */
												 	}else{
												 		//Get the similarity values based on Cosinus Similarity of parents
												 		double[] cosinusSimParent = getCosinusSimilarity(s1Parent, s2Parent);
												 		prefParentSimilarity = prefParentSimilarity+cosinusSimParent[0];
												 		//out.println("Similarity between "+o1.toString()+" and "+o2.toString()+" is "+onePreferenceSimilarity+"with preference similarity as "+preferenceSimilarity+" and parent similarity as "+parentSimilarity+" with preference count is "+prefCount2+" for preference "+prefCount);
												 		try{
													 		java.sql.Statement st4 = db.getCon().createStatement();
													 		st4.executeUpdate("INSERT INTO metapreferencesimilarityvalues (metapreference1URI, metapreference2URI, similarityValue) VALUES ('"+
																	s1Parent.toString()+"','"+s2Parent.toString()+"',"+cosinusSimParent[0]+")");
												 		}catch(SQLException se)
												 		{
												 			System.out.println("Meta preference with calculation sql error"+se.toString());
												 		}														 		}
												 		/*
														System.out.println("<" + s1 +"> and <"+s2+"> have preference parent similarity "+prefParentSimilarity+""
															+ " based on "+o1.toString()+"with "+s1Parent.toString()+" and "+o2.toString()+" with "+s2Parent.toString());
												 		 */
												}
											}catch(SQLException se){
												System.out.println(se.toString());
											}
											
										}
									}
									
									parentSimilarity = prefParentSimilarity/parentMatchCount;
								}
								try{
									//Save parent similarity values for preference1 and preference2
									java.sql.Statement st5 = db.getCon().createStatement();
									st5.executeUpdate("INSERT INTO parentsimilarityvalues (preference1URI, preference2URI, similarityValue) VALUES ('"+
												o1.toString()+"','"+o2.toString()+"',"+parentSimilarity+")");
									
									//Save basic preference similarity values for preference1 and preference2
									java.sql.Statement st6 = db.getCon().createStatement();
									st6.executeUpdate("INSERT INTO basicpreferencesimilarityvalues (preference1URI, preference2URI, similarityValue) VALUES ('"+
												o1.toString()+"','"+o2.toString()+"',"+preferenceSimilarity+")");
									
									//This is where preference similarity based on preference cosinus and parent similarity values.
									double otherPreferenceSimilarity = (preferenceSimilarity * 0.7 + parentSimilarity * 0.3);
									onePreferenceSimilarity += (preferenceSimilarity * 0.7 + parentSimilarity * 0.3);	
									//out.println("Similarity between "+o1.toString()+" and "+o2.toString()+" is "+onePreferenceSimilarity+"with preference similarity as "+preferenceSimilarity+" and parent similarity as "+parentSimilarity+" with preference count is "+prefCount2+" for preference "+prefCount);
								
									java.sql.Statement st7 = db.getCon().createStatement();
									st7.executeUpdate("INSERT INTO preferencesimilarityvalues (preference1URI, preference2URI, similarityValue) VALUES ('"+
												o1.toString()+"','"+o2.toString()+"',"+otherPreferenceSimilarity+")");
								}catch(SQLException se)
								{
									System.out.println("SQL error in preference : "+se.toString());
								}
									//out.println("1 row affected") 
							}
					}
				} 
				selfSimilarity += onePreferenceSimilarity/prefCount2; 
				//out.println("Total Similarity for "+o1.toString()+" is "+selfSimilarity+" with preference count is "+prefCount);
			}
			//Check if there is any preference?
			if(prefCount != 0)
				totalSelfSimilarity = selfSimilarity/prefCount; 
			else 
				totalSelfSimilarity = 0.0;
			//Preference based similarity value is added.
			SimilarityPair simP1 = new SimilarityPair(firstPerson,secondPerson,totalSelfSimilarity);
			similarityValues.add(simP1);
			//st.executeUpdate("INSERT INTO preference_similarity (uid1,uid2, simValue) VALUES ('"+
				//	simP1.getPerson1()+"','"+simP1.getPerson2()+"',"+simP1.getSimilarityValue()+")");
			//out.println("1 row affected");
			//System.out.println("<" + firstPerson +"> and <"+secondPerson+"> are "+simP1.getSimilarityValue()+" similar.");
			return totalSelfSimilarity;
	}
	public double calculatePersonalSimilaritySaveOptionWithMetaAndQuery(String firstPerson, String secondPerson) throws SQLException 
	{
		double totalSelfSimilarity= 0.0;
		double samePreferenceCount = 0.0;
		double person1PreferenceCount = 0.0;
		//double person2PreferenceCount = 0.0;
		
		Property subject = model.getProperty(SIM_NS+"subject");
		Property object = model.getProperty(SIM_NS+"object");
		Property weight = model.getProperty(SIM_NS+"weight");
		Property method = model.getProperty(SIM_NS+"method");
		Resource associationClass = model.getResource(SIM_NS+"Association");
		Resource preferenceSimilarityMethod = model.getResource(SIM_NS+"PreferenceSimilarity");
		
		//If two people are the same person
		if(firstPerson.equals(secondPerson))
		{
			//They are the same person
			SimilarityPair simP1 = new SimilarityPair(firstPerson,secondPerson,1.0);
			similarityValues.add(simP1);
			return 1.0;
		}

		//Get Same Preferences
		String prefSameQueryString = "SELECT (COUNT(DISTINCT ?pref1) AS ?SamePreferenceCount) WHERE{\n" + 
				"<"+firstPerson+"> foaf:topic_interest ?pref1.\n" + 
				"<"+secondPerson+"> foaf:topic_interest ?pref2.\n" + 
				"  FILTER(?pref1 = ?pref2)\n" + 
				"  }" ;
		AGQuery prefSparql2 = AGQueryFactory.create(prefSameQueryString);
		QueryExecution prefQE2 = AGQueryExecutionFactory.create(prefSparql2, model);
		ResultSet samePrefCountResult = prefQE2.execSelect();
		if(samePrefCountResult.hasNext())
		{
			String samePreferenceCountString = samePrefCountResult.next().get("SamePreferenceCount").toString();
			samePreferenceCountString = samePreferenceCountString.substring(0, samePreferenceCountString.length()-42);
			samePreferenceCount = Double.parseDouble(samePreferenceCountString);
		}
		
		//Get Preference Count of First Person and Second Person
		String prefCountQueryString = "SELECT (COUNT(DISTINCT ?pref1) AS ?preferenceCountPerson1) (COUNT(DISTINCT ?pref2) AS ?preferenceCountPerson2)  WHERE{\n" + 
				"<"+firstPerson+"> foaf:topic_interest ?pref1.\n" + 
				"<"+secondPerson+"> foaf:topic_interest ?pref2.\n" + 
				"	FILTER(?pref1 != ?pref2)\n" + 
				"  }	" ;
		AGQuery prefSparql3 = AGQueryFactory.create(prefCountQueryString);
		QueryExecution prefQE3 = AGQueryExecutionFactory.create(prefSparql3, model);
		ResultSet prefCountResult = prefQE3.execSelect();
		if(prefCountResult.hasNext())
		{
			QuerySolution countQuerySolution = prefCountResult.next();
			String person1PreferenceCountString = countQuerySolution.get("preferenceCountPerson1").toString();
			person1PreferenceCountString = person1PreferenceCountString.substring(0, person1PreferenceCountString.length()-42);
			person1PreferenceCount = Double.parseDouble(person1PreferenceCountString);
			//person2PreferenceCount = Double.parseDouble(countQuerySolution.get("preferenceCountPerson2").toString());
		}
		
		//SELF SIMILARITY : This is where self similarity is calculated based on the demographic properties.
		
		
		//This is where we should calculate the similarity of demographical properties of users. 
		//However there is no demographical properties of users at the moment due to privacy restrictions.
		
		//PREFERENCE SIMILARITY : This is where preference similarity is calculated based on the "topic_interest" property.
		//Get Different Preferences
		String prefDifferentQueryString = "SELECT ?pref1 ?pref2 WHERE{\n" + 
				"<"+firstPerson+"> foaf:topic_interest ?pref1.\n" + 
				"<"+secondPerson+"> foaf:topic_interest ?pref2.\n" +  
				"  }" ;
		AGQuery prefSparql = AGQueryFactory.create(prefDifferentQueryString);
		QueryExecution prefQE = AGQueryExecutionFactory.create(prefSparql, model);
		ResultSet resultsPref = prefQE.execSelect();
		double onePreferenceSimilarity = 0.0;
		while(resultsPref.hasNext())
		{
			QuerySolution resultPrefs = resultsPref.next();
			RDFNode pref1 = resultPrefs.get("pref1");
			RDFNode pref2 = resultPrefs.get("pref2");
			if(!pref1.equals(pref2))
			{	
				//PreferenceSimilarity must be calculated for each preference so it has to be initialized here.
				double preferenceSimilarity1 = 0.0;
				//double preferenceSimilarity2 = 0.0;
				double parentSimilarity = 0.0;
	
				//If there is a similarity among two preference discard the calculation
				String preferenceASKQueryString = "ASK {" + 
						"<http://purl.org/ontology/similarity/"+pref1+pref2+"> "
						+ "<"+method+"> <http://purl.org/ontology/similarity/PreferenceSimilarityOf"+pref1+pref2+">}";
				
				AGQuery askSparql = AGQueryFactory.create(preferenceASKQueryString);
				QueryExecution askQE = AGQueryExecutionFactory.create(askSparql, model);
				if(askQE.execAsk())
				{
					//If there is already similarity calculation among these two preferences
					//Get Similarity Value of Two Preferences
					String prefSimQueryString = "PREFIX sim:<http://purl.org/ontology/similarity/>"
							+ "SELECT ?simValue WHERE { \n" + 
							"             ?sim rdf:type sim:Association.\n" + 
							"             ?sim sim:method ?simMethod.\n" + 
							"             ?simMethod rdf:type sim:PreferenceSimilarity.\n" + 
							"  			  ?sim sim:subject <"+pref1+">.\n" + 
							"  			  ?sim sim:object <"+pref2+">. \n"
									+ "?simMethod sim:weight ?simValue." + 
							"}" ;
					AGQuery prefSimSparql = AGQueryFactory.create(prefSimQueryString);
					QueryExecution prefSimQE = AGQueryExecutionFactory.create(prefSimSparql, model);
					ResultSet simValueResult = prefSimQE.execSelect();
					if(simValueResult.hasNext())
					{
						String onePreferenceSimilarityString = simValueResult.next().get("simValue").toString();
						onePreferenceSimilarityString = onePreferenceSimilarityString.substring(0, onePreferenceSimilarityString.length()-41);
						onePreferenceSimilarity += Double.parseDouble(onePreferenceSimilarityString);
					}	
				}
				else
				{						
					//Get the similarity values based on Cosinus Similarity of two preferences
					double[] cosinusSim = getCosinusSimilarityWithQuery(pref1, pref2);
					preferenceSimilarity1 = cosinusSim[0];
					//Todo:Preference Similarity is personal or not?
					//preferenceSimilarity2 = cosinusSim[1];
					
					//PREFERENCE PARENT SIMILARITY
					//Compare the parents
					ResultSet s1Parents = getParents(pref1);
					ResultSet s2Parents = getParents(pref2);
					if(s1Parents.equals(null)||s2Parents.equals(null))
					{
						//There are no parents or at least one of them is null
						parentSimilarity = 0.0;			
					}else{
						parentSimilarity = getParentSimilaritywithQuery(pref1,pref2);
					}
					//Creation of similarity constructs for similarity representation
					Resource similarity1Preference = model.createResource("http://purl.org/ontology/similarity/"+pref1+pref2);
					model.add(similarity1Preference, RDF.type,associationClass);
					model.add(similarity1Preference,subject,pref1);
					model.add(similarity1Preference,object,pref2);
					
					Resource similarityPreference1Ind = model.createResource("http://purl.org/ontology/similarity/PreferenceSimilarityOf"+pref1+pref2);
					model.add(similarityPreference1Ind, RDF.type, preferenceSimilarityMethod);
					model.add(similarity1Preference,method,similarityPreference1Ind);
					
					//This is where preference similarity based on preference cosinus and parent similarity values.
					double otherPreferenceSimilarity = (preferenceSimilarity1 * 0.7 + parentSimilarity * 0.3);
					//Preference based similarity value is added.
					model.add(similarityPreference1Ind,weight,model.createTypedLiteral(new Double(otherPreferenceSimilarity)));
					onePreferenceSimilarity += otherPreferenceSimilarity;	
				} 
			}
		}
	//Check if there is any preference?
	if(onePreferenceSimilarity != 0)
		totalSelfSimilarity = (onePreferenceSimilarity+samePreferenceCount)/person1PreferenceCount; 
	else 
		totalSelfSimilarity = 0.0;
	//Preference based similarity value is added.
	SimilarityPair simP1 = new SimilarityPair(firstPerson,secondPerson,totalSelfSimilarity);
	similarityValues.add(simP1);
	return totalSelfSimilarity;
}
	private double getParentSimilaritywithQuery(RDFNode pref1, RDFNode pref2) {
		System.out.println("Parent Similarity Of "+pref1+" and "+pref2);
		//double person2PreferenceCount = 0.0;
		double oneMetaPreferenceSimilarity = 0.0;
		double sameMetaPreferenceCount = 0.0;
		double metaPreference1Count = 0.0;
		//double metaPreference2Count = 0.0;
		
		Property subject = model.getProperty(SIM_NS+"subject");
		Property object = model.getProperty(SIM_NS+"object");
		Property weight = model.getProperty(SIM_NS+"weight");
		Property method = model.getProperty(SIM_NS+"method");
		Resource associationClass = model.getResource(SIM_NS+"Association");
		Resource metaPreferenceSimilarityMethod = model.getResource(SIM_NS+"MetaPreferenceSimilarity");
		Resource cosinusSimilarityMethod = model.getResource(SIM_NS+"CosinusSimilarity");
		
		//PreferenceSimilarity must be calculated for each preference so it has to be initialized here.
		double metaPreferenceSimilarity1 = 0.0;
		//double preferenceSimilarity2 = 0.0;
		
		//Get Same Preferences
		String metaPrefSameQueryString = "select (COUNT(?o1) AS ?SameMetaPreferenceCount) {<"+pref1+"> rdf:type ?o1.\n" + 
				"                <"+pref2+"> rdf:type ?o2.\n" + 
				"                FILTER(?o1 = ?o2)\n" + 
				"           }" ;
		AGQuery metaPrefSparql2 = AGQueryFactory.create(metaPrefSameQueryString);
		QueryExecution metaPrefQE2 = AGQueryExecutionFactory.create(metaPrefSparql2, model);
		ResultSet sameMetaPrefCountResult = metaPrefQE2.execSelect();
		if(sameMetaPrefCountResult.hasNext())
		{
			String sameMetaPreferenceCountString = sameMetaPrefCountResult.next().get("SameMetaPreferenceCount").toString();
			sameMetaPreferenceCountString = sameMetaPreferenceCountString.substring(0, sameMetaPreferenceCountString.length()-42);
			sameMetaPreferenceCount = Double.parseDouble(sameMetaPreferenceCountString);
		}
		//Get Number Of Super Classes
		String metaPrefCountQueryString = "select (COUNT(?o1) AS ?metaPreferenceCount1) (COUNT(?o2) AS ?metaPreferenceCount2) "
				+ "{"
				+ "	<"+pref1+"> rdf:type ?o1.\n" + 
				"  	<"+pref2+"> rdf:type ?o2.\n" +
				"				 FILTER(!regex(str(?o1),\"^http://www.wikidata.org/entity/\")&&!regex(str(?o1),\"^http://umbel.org/umbel/\")&&!regex(str(?o1),\"^http://dbpedia.org/class/yago/\"))" + 
				"				 FILTER(!regex(str(?o2),\"^http://www.wikidata.org/entity/\")&&!regex(str(?o2),\"^http://umbel.org/umbel/\")&&!regex(str(?o2),\"^http://dbpedia.org/class/yago/\"))" +    
				"  }" ;
		AGQuery metaPrefSparql4 = AGQueryFactory.create(metaPrefCountQueryString);
		QueryExecution metaPrefQE4 = AGQueryExecutionFactory.create(metaPrefSparql4, model);
		ResultSet metaPrefCountResult = metaPrefQE4.execSelect();
		if(metaPrefCountResult.hasNext())
		{
			String metaPreference1CountString = metaPrefCountResult.next().get("metaPreferenceCount1").toString();
			metaPreference1CountString = metaPreference1CountString.substring(0, metaPreference1CountString.length()-42);
			metaPreference1Count = Double.parseDouble(metaPreference1CountString);
			/*
			String metaPreference2CountString = metaPrefCountResult.next().get("metaPreferenceCount2").toString();
			metaPreference2CountString = metaPreference2CountString.substring(0, metaPreference2CountString.length()-42);
			metaPreference2Count = Double.parseDouble(metaPreference2CountString);*/
		}
		//Get Different Preferences
		String metaPrefDifferentQueryString = "select ?o1 ?o2 {<"+pref1+"> rdf:type ?o1.\n" + 
				"                <"+pref2+"> rdf:type ?o2.\n" + 
				"                FILTER(?o1 != ?o2)\n"+
				"				 FILTER(!regex(str(?o1),\"^http://www.wikidata.org/entity/\")&&!regex(str(?o1),\"^http://umbel.org/umbel/\")&&!regex(str(?o1),\"^http://dbpedia.org/class/yago/\"))" + 
				"				 FILTER(!regex(str(?o2),\"^http://www.wikidata.org/entity/\")&&!regex(str(?o2),\"^http://umbel.org/umbel/\")&&!regex(str(?o2),\"^http://dbpedia.org/class/yago/\"))" +    
				"           }" ;
		AGQuery metaPrefSparql3 = AGQueryFactory.create(metaPrefDifferentQueryString);
		QueryExecution metaPrefQE3 = AGQueryExecutionFactory.create(metaPrefSparql3, model);
		ResultSet differentMetaPrefCountResult = metaPrefQE3.execSelect();
		while(differentMetaPrefCountResult.hasNext())
		{
			QuerySolution metaPreferenceResultSet = differentMetaPrefCountResult.next();
			RDFNode metaPreference1 = metaPreferenceResultSet.get("o1");
			//String metaPreference1String = metaPreference1.toString();
			RDFNode metaPreference2 = metaPreferenceResultSet.get("o2");
			//String metaPreference2String = metaPreference2.toString();
		
			//If there is a similarity among two preference discard the calculation
			String metaPreferenceASKQueryString = "ASK {" + 
					"<http://purl.org/ontology/similarity/"+metaPreference1+metaPreference2+"> "
					+ "<"+method+"> <http://purl.org/ontology/similarity/MetaPreferenceSimilarityOf"+metaPreference1+metaPreference2+">}";
			
			AGQuery askSparql = AGQueryFactory.create(metaPreferenceASKQueryString);
			QueryExecution pageQE = AGQueryExecutionFactory.create(askSparql, model);
			if(pageQE.execAsk())
			{
				//If there is already similarity calculation among these two preferences
				//Get Similarity Value of Two Preferences
				String metaPrefSimQueryString = "PREFIX sim:<http://purl.org/ontology/similarity/>"
						+ "SELECT ?simValue WHERE{ \n" + 
						"             ?sim rdf:type sim:Association.\n" + 
						"             ?sim sim:method ?simMethod.\n" + 
						"             ?simMethod rdf:type sim:MetaPreferenceSimilarity.\n" + 
						"  			  ?sim sim:subject <"+metaPreference1+">.\n" + 
						"  			  ?sim sim:object <"+metaPreference2+">. \n"
								+ "?simMethod sim:method ?simValue." + 
						"}" ;
				AGQuery metaPrefSimSparql = AGQueryFactory.create(metaPrefSimQueryString);
				QueryExecution metaPrefSimQE = AGQueryExecutionFactory.create(metaPrefSimSparql, model);
				ResultSet simValueResult = metaPrefSimQE.execSelect();
				if(simValueResult.hasNext())
				{
					String metaPreference1CountString = simValueResult.next().get("simValue").toString();
					metaPreference1CountString = metaPreference1CountString.substring(0, metaPreference1CountString.length()-41);
					oneMetaPreferenceSimilarity += Double.parseDouble(metaPreference1CountString);
				}	
			}
			else
			{	//Check these two preferences are connected in TBOX
				if(checkPreferencesConnectionWithTBOXCheck(metaPreference1.toString(),metaPreference2.toString()))
				{					
					String cosinusASKQueryString = "ASK {" + 
							"<http://purl.org/ontology/similarity/"+metaPreference1+metaPreference2+"> "
							+ "<"+method+"> <http://purl.org/ontology/similarity/CosinusSimilarityOf"+metaPreference1+metaPreference2+">}";
					
					AGQuery askCosinusSparql = AGQueryFactory.create(cosinusASKQueryString);
					QueryExecution askCosinusQE = AGQueryExecutionFactory.create(askCosinusSparql, model);
					if(!askCosinusQE.execAsk())
					{
						double[] cosinusSim = getCosinusSimilarityWithQuery(metaPreference1, metaPreference2);
						metaPreferenceSimilarity1 = cosinusSim[0];
						//Creation of similarity constructs for similarity representation
						Resource similarity1Preference = model.createResource("http://purl.org/ontology/similarity/"+metaPreference1+metaPreference2);
						model.add(similarity1Preference, RDF.type,associationClass);
						model.add(similarity1Preference,subject,metaPreference1);
						model.add(similarity1Preference,object,metaPreference2);
						
						Resource similarityPreference1Ind = model.createResource("http://purl.org/ontology/similarity/CosinusSimilarityOf"+metaPreference1+metaPreference2);
						model.add(similarityPreference1Ind, RDF.type, cosinusSimilarityMethod);
						model.add(similarity1Preference,method,similarityPreference1Ind);
						model.add(similarityPreference1Ind,weight,model.createTypedLiteral(new Double(metaPreferenceSimilarity1)));
					}else {
						String cosinusSimQueryString = "PREFIX sim:<http://purl.org/ontology/similarity/>"
								+ "SELECT ?simValue WHERE { \n" + 
								"			<http://purl.org/ontology/similarity/CosinusSimilarityOf"+metaPreference1+metaPreference2+"> sim:weight ?simValue." + 
								"}" ;
						AGQuery cosinusSimSparql = AGQueryFactory.create(cosinusSimQueryString);
						QueryExecution cosinusSimQE = AGQueryExecutionFactory.create(cosinusSimSparql, model);
						ResultSet simValueResult = cosinusSimQE.execSelect();
						if(simValueResult.hasNext())
						{
							String onePreferenceSimilarityString = simValueResult.next().get("simValue").toString();
							onePreferenceSimilarityString = onePreferenceSimilarityString.substring(0, onePreferenceSimilarityString.length()-41);
							metaPreferenceSimilarity1 = Double.parseDouble(onePreferenceSimilarityString);
						}	
					}
					
					//Creation of similarity constructs for similarity representation
					Resource similarity1MetaPreference = model.createResource("http://purl.org/ontology/similarity/"+metaPreference1+metaPreference2);
					model.add(similarity1MetaPreference, RDF.type,associationClass);
					model.add(similarity1MetaPreference,subject,metaPreference1);
					model.add(similarity1MetaPreference,object,metaPreference2);
					
					Resource similarityMetaPreference1Ind = model.createResource("http://purl.org/ontology/similarity/MetaPreferenceSimilarityOf"+metaPreference1+metaPreference2);
					model.add(similarityMetaPreference1Ind, RDF.type, metaPreferenceSimilarityMethod);
					model.add(similarity1MetaPreference,method,similarityMetaPreference1Ind);
		
					//Preference based similarity value is added.
					model.add(similarityMetaPreference1Ind,weight,model.createTypedLiteral(new Double(metaPreferenceSimilarity1)));
					oneMetaPreferenceSimilarity += metaPreferenceSimilarity1;
				}
			}
		}
		Double metaPreferenceSimilarity = (oneMetaPreferenceSimilarity+sameMetaPreferenceCount)/metaPreference1Count;
		return metaPreferenceSimilarity;
	}
	
	//This is the test method for similarity calculation for two inputs by saving preference and meta preference similarities
	public double calculatePersonalSimilaritySaveOptionWithMetaPearsonCorrelation(String firstPerson, String secondPerson) throws SQLException 
	{
			//Get all preferences
			String prefQueryString = "SELECT ?o WHERE {{<"+firstPerson+"> <"+MY_FOAF_NS+"topic_interest> ?o.}UNION "
							+"{<"+firstPerson+"> <"+FOAF_NS+"topic_interest> ?o.} "
							+ "}";
			AGQuery prefSparql = AGQueryFactory.create(prefQueryString);
			QueryExecution prefQE = AGQueryExecutionFactory.create(prefSparql, model);
			//ResultSet resultsPref = prefQE.execSelect();
			// System.out.format("%s %s %s\n", s, p, o);
			//System.out.println(" { <" + s1 +">  <"+o1+"> }");
			
			//We create a personal similarity feature for all people
			//PersonalSimilarity pSim =  new PersonalSimilarity(s);
			//Get all preferences for other people
			String prefQueryString2 = "SELECT ?o WHERE {{<"+secondPerson+"> <"+MY_FOAF_NS+"topic_interest> ?o.}UNION "
								+"{<"+secondPerson+"> <"+FOAF_NS+"topic_interest> ?o.} "
								+ "}";
			AGQuery prefSparql2 = AGQueryFactory.create(prefQueryString2);
			QueryExecution prefQE2 = AGQueryExecutionFactory.create(prefSparql2, model);
						
			//If two people are the same person
			if(firstPerson.equals(secondPerson))
			{
				//They are the same person
				SimilarityPair simP1 = new SimilarityPair(firstPerson,secondPerson,1.0);
				similarityValues.add(simP1);
				//String sqlSentence = "INSERT INTO preference_similarity (uid1,uid2,simValue) VALUES ('"+
					//	simP1.getPerson1().toString()+"','"+simP1.getPerson2().toString()+"',"+simP1.getSimilarityValue()+")";
				//st.executeUpdate(sqlSentence);
				//out.println("1 row affected");
				//System.out.println("<" + firstPerson +"> and <"+secondPerson+"> are "+simP1.getSimilarityValue()+" similar.");
				return 1.0;
			}
			//SELF SIMILARITY : This is where self similarity is calculated based on the demographic properties.
			double selfSimilarity = 0.0;
			double prefCount = 0.0;
			double totalSelfSimilarity= 0.0;
			
			//This is where we should calculate the similarity of demographical properties of users. 
			//However there is no demographical properties of users at the moment due to privacy restrictions.
			
			//PREFERENCE SIMILARITY : This is where preference similarity is calculated based on the "topic_interest" property.
			ResultSet resultsPref = prefQE.execSelect();
			while(resultsPref.hasNext())
			{
				QuerySolution resultPrefs = resultsPref.next();
				RDFNode o1 = resultPrefs.get("o");
				//This count must be based on Person1 because of personal similarity calculation
				prefCount++;
				//PreferenceSimilarity must be calculated for each preference so it has to be initialized here.
				double onePreferenceSimilarity = 0.0;
				double preferenceSimilarity = 0.0;
				double parentSimilarity = 0.0;
				ResultSet resultsPref2 = prefQE2.execSelect();
				double prefCount2 = 0.0;
				while(resultsPref2.hasNext())
				{
					prefCount2++;
					QuerySolution resultPrefs2 = resultsPref2.next();
					RDFNode o2 = resultPrefs2.get("o");
					//Check if this is calculated before? preferencesimilarityvalues
					java.sql.Statement st2 = db.getCon().createStatement();
					java.sql.ResultSet similarityValueResultSet = st2.executeQuery("SELECT similarityValue FROM preferencesimilarityvalues_pearson WHERE preference1URI='"+
						o1.toString()+"' AND preference2URI='"+o2.toString()+"'");
					if(similarityValueResultSet.next())
					{
						 //It has been calculated before
						 Double simValue = similarityValueResultSet.getDouble("similarityValue");
						 //This has not been normalized!!!
						 onePreferenceSimilarity += simValue;
					}else{
							//They have a same preference
							if(o1.toString().equals(o2.toString()))
							{
								//Same Preference
								//This is where similarity calculated
								selfSimilarity = selfSimilarity+1;
								/*
								System.out.println("<" + s1 +"> and <"+s2+"> have self similarity "+selfSimilarity+""
										+ " based on "+o1.toString()+" and "+o2.toString());
								*/
							}else{
								//Get the similarity values based on Pearson Correlation Similarity of two preferences
								double[] pearsonCorrelationSim = getPearsonCorrelationSimilarity(o1, o2);
								preferenceSimilarity = pearsonCorrelationSim[0];
								/*
								out.println("<" + s1 +"> and <"+s2+"> have preference similarity "+selfSimilarity+""
										+ " based on "+o1.toString()+" and "+o2.toString());
								*/	
										
								//PREFERENCE PARENT SIMILARITY
								//Compare the parents
								ResultSet s1Parents = getParents(o1);
								ResultSet s2Parents = getParents(o2);
								if(s1Parents.equals(null)||s2Parents.equals(null))
								{
									//There are no parents or at least one of them is null
									parentSimilarity = 0.0;
									
								}else{
									//Similar ones must be compared with parents and self
									double prefParentSimilarity = 0.0;
									int parentMatchCount = 0;
									while(s1Parents.hasNext())
									{
										//Get the next parent of the first person's preference
										QuerySolution s1ParentsList =  s1Parents.next();
										RDFNode s1Parent = s1ParentsList.get("o");
										//This has to be done here because parent similarity is also personal.
										parentMatchCount++;
										while(s2Parents.hasNext())
										{
											
											//Get the next parent of the second person's preference
											QuerySolution s2ParentsList =  s2Parents.next();
											RDFNode s2Parent = s2ParentsList.get("o");
											//Check if this is calculated before? metapreferencesimilarityvalues
											java.sql.Statement st3 = db.getCon().createStatement();
											try{
												java.sql.ResultSet metasimilarityValueResultSet = st3.executeQuery("SELECT similarityValue FROM metapreferencesimilarityvalues_pearson WHERE metapreference1URI='"+
													s1Parent.toString()+"' AND metapreference2URI='"+s2Parent.toString()+"'");
												if(metasimilarityValueResultSet.next())
												{
													 //It has been calculated before
													 Double simValue = metasimilarityValueResultSet.getDouble("similarityValue");
													 prefParentSimilarity += simValue;
												}else{
												 	//Compare the parents
												 	if(s1Parent.toString().equals(s2Parent.toString()))
												 	{
												 		//Parents are equal
												 		//This is where similarity calculated
												 		prefParentSimilarity = prefParentSimilarity+1;
												 		try{
													 		java.sql.Statement st4 = db.getCon().createStatement();
													 		st4.executeUpdate("INSERT INTO metapreferencesimilarityvalues_pearson (metapreference1URI, metapreference2URI, similarityValue) VALUES ('"+
																	s1Parent.toString()+"','"+s2Parent.toString()+"',"+1.0+")");
												 		}catch(SQLException se){
															System.out.println("Meta preference sql error"+se.toString());
														}
												 		/*
														System.out.println("<" + s1 +"> and <"+s2+"> have preference parent similarity "+prefParentSimilarity+""
															+ " based on "+o1.toString()+"with "+s1Parent.toString()+" and "+o2.toString()+" with "+s2Parent.toString());
												 		 */
												 	}else{
												 		//Get the similarity values based on Cosinus Similarity of parents
												 		double[] pearsonCorrelationSimParent = getPearsonCorrelationSimilarity(s1Parent, s2Parent);
												 		prefParentSimilarity = prefParentSimilarity+pearsonCorrelationSimParent[0];
												 		//out.println("Similarity between "+o1.toString()+" and "+o2.toString()+" is "+onePreferenceSimilarity+"with preference similarity as "+preferenceSimilarity+" and parent similarity as "+parentSimilarity+" with preference count is "+prefCount2+" for preference "+prefCount);
												 		try{
													 		java.sql.Statement st4 = db.getCon().createStatement();
													 		st4.executeUpdate("INSERT INTO metapreferencesimilarityvalues_pearson (metapreference1URI, metapreference2URI, similarityValue) VALUES ('"+
																	s1Parent.toString()+"','"+s2Parent.toString()+"',"+pearsonCorrelationSimParent[0]+")");
												 		}catch(SQLException se)
												 		{
												 			System.out.println("Meta preference with calculation sql error"+se.toString());
												 		}														 		}
												 		/*
														System.out.println("<" + s1 +"> and <"+s2+"> have preference parent similarity "+prefParentSimilarity+""
															+ " based on "+o1.toString()+"with "+s1Parent.toString()+" and "+o2.toString()+" with "+s2Parent.toString());
												 		 */
												}
											}catch(SQLException se){
												System.out.println(se.toString());
											}
											
										}
									}
									//This is where parentSimilarity is calculated.
									parentSimilarity = prefParentSimilarity/parentMatchCount;	
								}
								//This is where preference similarity based on preference cosinus and parent similarity values.
								double otherPreferenceSimilarity = (preferenceSimilarity * 0.7 + parentSimilarity * 0.3);
								onePreferenceSimilarity += (preferenceSimilarity * 0.7 + parentSimilarity * 0.3);	
								//out.println("Similarity between "+o1.toString()+" and "+o2.toString()+" is "+onePreferenceSimilarity+"with preference similarity as "+preferenceSimilarity+" and parent similarity as "+parentSimilarity+" with preference count is "+prefCount2+" for preference "+prefCount);
								try{
									java.sql.Statement st5 = db.getCon().createStatement();
									st5.executeUpdate("INSERT INTO preferencesimilarityvalues_pearson (preference1URI, preference2URI, similarityValue) VALUES ('"+
												o1.toString()+"','"+o2.toString()+"',"+otherPreferenceSimilarity+")");
								}catch(SQLException se)
								{
									System.out.println("SQL error in preference : "+se.toString());
								}
									//out.println("1 row affected") 
							}
					}
				} 
				selfSimilarity += onePreferenceSimilarity/prefCount2; 
				//out.println("Total Similarity for "+o1.toString()+" is "+selfSimilarity+" with preference count is "+prefCount);
			}
			//Check if there is any preference?
			if(prefCount != 0)
				totalSelfSimilarity = selfSimilarity/prefCount; 
			else 
				totalSelfSimilarity = 0.0;
			//Preference based similarity value is added.
			SimilarityPair simP1 = new SimilarityPair(firstPerson,secondPerson,totalSelfSimilarity);
			similarityValues.add(simP1);
			//st.executeUpdate("INSERT INTO preference_similarity (uid1,uid2, simValue) VALUES ('"+
				//	simP1.getPerson1()+"','"+simP1.getPerson2()+"',"+simP1.getSimilarityValue()+")");
			//out.println("1 row affected");
			//System.out.println("<" + firstPerson +"> and <"+secondPerson+"> are "+simP1.getSimilarityValue()+" similar.");
			return totalSelfSimilarity;
		}
	//This is the test method for similarity calculation for two inputs by saving preference and meta preference similarities
	public double calculatePersonalSimilaritySaveOptionWithMetaAndPersonalCenter(String firstPerson, String secondPerson) throws SQLException {
				//Get all preferences
				String prefQueryString = "SELECT ?o WHERE {{<"+firstPerson+"> <"+MY_FOAF_NS+"topic_interest> ?o.}UNION "
								+"{<"+firstPerson+"> <"+FOAF_NS+"topic_interest> ?o.} "
								+ "}";
				AGQuery prefSparql = AGQueryFactory.create(prefQueryString);
				QueryExecution prefQE = AGQueryExecutionFactory.create(prefSparql, model);
				//ResultSet resultsPref = prefQE.execSelect();
				// System.out.format("%s %s %s\n", s, p, o);
				//System.out.println(" { <" + s1 +">  <"+o1+"> }");
				
				//We create a personal similarity feature for all people
				//PersonalSimilarity pSim =  new PersonalSimilarity(s);
				//Get all preferences for other people
				String prefQueryString2 = "SELECT ?o WHERE {{<"+secondPerson+"> <"+MY_FOAF_NS+"topic_interest> ?o.}UNION "
									+"{<"+secondPerson+"> <"+FOAF_NS+"topic_interest> ?o.} "
									+ "}";
				AGQuery prefSparql2 = AGQueryFactory.create(prefQueryString2);
				QueryExecution prefQE2 = AGQueryExecutionFactory.create(prefSparql2, model);
							
				//If two people are the same person
				if(firstPerson.equals(secondPerson))
				{
					//They are the same person
					SimilarityPair simP1 = new SimilarityPair(firstPerson,secondPerson,1.0);
					similarityValues.add(simP1);
					//String sqlSentence = "INSERT INTO preference_similarity (uid1,uid2,simValue) VALUES ('"+
						//	simP1.getPerson1().toString()+"','"+simP1.getPerson2().toString()+"',"+simP1.getSimilarityValue()+")";
					//st.executeUpdate(sqlSentence);
					//out.println("1 row affected");
					System.out.println("<" + firstPerson +"> and <"+secondPerson+"> are "+simP1.getSimilarityValue()+" similar.");
					return 1.0;
				}
				//SELF SIMILARITY : This is where self similarity is calculated based on the demographic properties.
				double selfSimilarity = 0.0;
				double prefCount = 0.0;
				
				//This is where we should calculate the similarity of demographical properties of users. 
				//However there is no demographical properties of users at the moment due to privacy restrictions.
				
				//PREFERENCE SIMILARITY : This is where preference similarity is calculated based on the "topic_interest" property.
				ResultSet resultsPref = prefQE.execSelect();
				while(resultsPref.hasNext())
				{
					QuerySolution resultPrefs = resultsPref.next();
					RDFNode o1 = resultPrefs.get("o");
					//This count must be based on Person1 because of personal similarity calculation
					prefCount++;
					//PreferenceSimilarity must be calculated for each preference so it has to be initialized here.
					double onePreferenceSimilarity = 0.0;
					double preferenceSimilarity = 0.0;
					double parentSimilarity = 0.0;
					ResultSet resultsPref2 = prefQE2.execSelect();
					double prefCount2 = 0.0;
					while(resultsPref2.hasNext())
					{
						
						prefCount2++;
						QuerySolution resultPrefs2 = resultsPref2.next();
						RDFNode o2 = resultPrefs2.get("o");
						//Check if this is calculated before? preferencesimilarityvalues
						 java.sql.Statement st2 = db.getCon().createStatement();
						 java.sql.ResultSet similarityValueResultSet = st2.executeQuery("SELECT similarityValue FROM preferencesimilarityvaluesmore WHERE preference1URI='"+
							o1.toString()+"' AND preference2URI='"+o2.toString()+"'");
						 if(similarityValueResultSet.next())
						 {
							 //It has been calculated before
							 Double simValue = similarityValueResultSet.getDouble("similarityValue");
							 onePreferenceSimilarity += simValue;
						 }else{
								//They have a same preference
								if(o1.toString().equals(o2.toString()))
								{
									//Same Preference
									//This is where similarity calculated
									selfSimilarity = selfSimilarity+1;
									/*
									System.out.println("<" + s1 +"> and <"+s2+"> have self similarity "+selfSimilarity+""
											+ " based on "+o1.toString()+" and "+o2.toString());
									*/
								}else{
									//Get the similarity values based on Cosinus Similarity of two preferences
									//double[] cosinusSim = getCosinusSimilarityPersonalCentre(o1, o2);
									double[] cosinusSim = getCosinusSimilarity(o1, o2);
									preferenceSimilarity = cosinusSim[0];
									/*
									out.println("<" + s1 +"> and <"+s2+"> have preference similarity "+selfSimilarity+""
											+ " based on "+o1.toString()+" and "+o2.toString());
									*/	
											
									//PREFERENCE PARENT SIMILARITY
									//Compare the parents
									ResultSet s1Parents = getParents(o1);
									ResultSet s2Parents = getParents(o2);
									if(s1Parents.equals(null)||s2Parents.equals(null))
									{
										//There are no parents or at least one of them is null
										parentSimilarity = 0.0;
										
									}else{
										//Similar ones must be compared with parents and self
										double prefParentSimilarity = 0.0;
										int parentMatchCount = 0;
										while(s1Parents.hasNext())
										{
											//Get the next parent of the first person's preference
											QuerySolution s1ParentsList =  s1Parents.next();
											RDFNode s1Parent = s1ParentsList.get("o");
											//This has to be done here because parent similarity is also personal.
											parentMatchCount++;
											while(s2Parents.hasNext())
											{
												
												//Get the next parent of the second person's preference
												QuerySolution s2ParentsList =  s2Parents.next();
												RDFNode s2Parent = s2ParentsList.get("o");
												//Check if this is calculated before? metapreferencesimilarityvalues
												java.sql.Statement st3 = db.getCon().createStatement();
												java.sql.ResultSet metasimilarityValueResultSet = st3.executeQuery("SELECT similarityValue FROM metapreferencesimilarityvaluesmore WHERE metapreference1URI='"+
													s1Parent.toString()+"' AND metapreference2URI='"+s2Parent.toString()+"'");
												if(metasimilarityValueResultSet.next())
												{
													 //It has been calculated before
													 Double simValue = metasimilarityValueResultSet.getDouble("similarityValue");
													 prefParentSimilarity += simValue;
												}else{
												 	//Compare the parents
												 	if(s1Parent.toString().equals(s2Parent.toString()))
												 	{
												 		//Parents are equal
												 		//This is where similarity calculated
												 		prefParentSimilarity = prefParentSimilarity+1;
												 		java.sql.Statement st4 = db.getCon().createStatement();
												 		st4.executeUpdate("INSERT INTO metapreferencesimilarityvaluesmore (metapreference1URI, metapreference2URI, similarityValue) VALUES ('"+
																s1Parent.toString()+"','"+s2Parent.toString()+"',"+1.0+")");
												 		/*
														System.out.println("<" + s1 +"> and <"+s2+"> have preference parent similarity "+prefParentSimilarity+""
															+ " based on "+o1.toString()+"with "+s1Parent.toString()+" and "+o2.toString()+" with "+s2Parent.toString());
												 		 */
												 	}else{
												 		//Get the similarity values based on Cosinus Similarity of parents
												 		//double[] cosinusSimParent = getCosinusSimilarityPersonalCentre(s1Parent, s2Parent);
												 		double[] cosinusSimParent = getCosinusSimilarity(s1Parent, s2Parent);
												 		if(cosinusSimParent[0] > 1.0)
												 			System.out.println("Similarity Failure : "+cosinusSimParent[0]);
												 		prefParentSimilarity = prefParentSimilarity+cosinusSimParent[0];
												 		//out.println("Similarity between "+o1.toString()+" and "+o2.toString()+" is "+onePreferenceSimilarity+"with preference similarity as "+preferenceSimilarity+" and parent similarity as "+parentSimilarity+" with preference count is "+prefCount2+" for preference "+prefCount);
												 		java.sql.Statement st4 = db.getCon().createStatement();
												 		st4.executeUpdate("INSERT INTO metapreferencesimilarityvaluesmore (metapreference1URI, metapreference2URI, similarityValue) VALUES ('"+
																s1Parent.toString()+"','"+s2Parent.toString()+"',"+cosinusSimParent[0]+")");
												 		/*
														System.out.println("<" + s1 +"> and <"+s2+"> have preference parent similarity "+prefParentSimilarity+""
															+ " based on "+o1.toString()+"with "+s1Parent.toString()+" and "+o2.toString()+" with "+s2Parent.toString());
												 		 */
												 	}
												 }
											}
										}
										
										//This is where parentSimilarity is calculated.
										parentSimilarity = prefParentSimilarity/parentMatchCount;											
										
									}
									
									//This is where preference similarity based on preference cosinus and parent similarity values.
									double otherPreferenceSimilarity = (preferenceSimilarity * 0.7 + parentSimilarity * 0.3);
									onePreferenceSimilarity += (preferenceSimilarity * 0.7 + parentSimilarity * 0.3);	
									//out.println("Similarity between "+o1.toString()+" and "+o2.toString()+" is "+onePreferenceSimilarity+"with preference similarity as "+preferenceSimilarity+" and parent similarity as "+parentSimilarity+" with preference count is "+prefCount2+" for preference "+prefCount);
									java.sql.Statement st5 = db.getCon().createStatement();
									st5.executeUpdate("INSERT INTO preferencesimilarityvaluesmore (preference1URI, preference2URI, similarityValue) VALUES ('"+
												o1.toString()+"','"+o2.toString()+"',"+otherPreferenceSimilarity+")");
										//out.println("1 row affected") 
								}
						 }
					}
					selfSimilarity += onePreferenceSimilarity/prefCount2; 
					//out.println("Total Similarity for "+o1.toString()+" is "+selfSimilarity+" with preference count is "+prefCount);
				}
				//Check if there is any preference?
				if(prefCount != 0)
					selfSimilarity /= prefCount; 
				//Preference based similarity value is added.
				SimilarityPair simP1 = new SimilarityPair(firstPerson,secondPerson,selfSimilarity);
				similarityValues.add(simP1);
				//st.executeUpdate("INSERT INTO preference_similarity (uid1,uid2, simValue) VALUES ('"+
					//	simP1.getPerson1()+"','"+simP1.getPerson2()+"',"+simP1.getSimilarityValue()+")");
				//out.println("1 row affected");
				//System.out.println("<" + firstPerson +"> and <"+secondPerson+"> are "+simP1.getSimilarityValue()+" similar.");
				return selfSimilarity;
					
						
					/*
					double preferenceSimilarity = pSim.getPreferenceSimilarity(s2);
					double socialSimilarity = pSim.getSocialSimilarity(s2);
					double profileSimilarity = pSim.getProfileSimilarity(s2);
					//We are calculating personal similarity as the mean of three similarity metrics.
					double personalSimilarity = (preferenceSimilarity + socialSimilarity + profileSimilarity)/3;
					*/
		}
	//This is the test method for similarity calculation for two inputs by saving preference and meta preference similarities with Query Enchancing
	public double calculatePersonalSimilaritySaveOptionWithMetaWithQuery(String firstPerson, String secondPerson) throws SQLException 
	{
			//Get all preferences for First Person
			String prefQueryString = "SELECT ?o WHERE {{<"+firstPerson+"> <"+MY_FOAF_NS+"topic_interest> ?o.}UNION "
							+"{<"+firstPerson+"> <"+FOAF_NS+"topic_interest> ?o.} "
							+ "}";
			AGQuery prefSparql = AGQueryFactory.create(prefQueryString);
			QueryExecution prefQE = AGQueryExecutionFactory.create(prefSparql, model);
			
			//Get all preferences for Second Person
			String prefQueryString2 = "SELECT ?o WHERE {{<"+secondPerson+"> <"+MY_FOAF_NS+"topic_interest> ?o.}UNION "
								+"{<"+secondPerson+"> <"+FOAF_NS+"topic_interest> ?o.} "
								+ "}";
			AGQuery prefSparql2 = AGQueryFactory.create(prefQueryString2);
			QueryExecution prefQE2 = AGQueryExecutionFactory.create(prefSparql2, model);
						
			//If two people are the same person
			if(firstPerson.equals(secondPerson))
			{
				//They are the same person
				SimilarityPair simP1 = new SimilarityPair(firstPerson,secondPerson,1.0);
				similarityValues.add(simP1);
				//String sqlSentence = "INSERT INTO preference_similarity (uid1,uid2,simValue) VALUES ('"+
					//	simP1.getPerson1().toString()+"','"+simP1.getPerson2().toString()+"',"+simP1.getSimilarityValue()+")";
				//st.executeUpdate(sqlSentence);
				//out.println("1 row affected");
				//System.out.println("<" + firstPerson +"> and <"+secondPerson+"> are "+simP1.getSimilarityValue()+" similar.");
				return 1.0;
			}
			//SELF SIMILARITY : This is where self similarity is calculated based on the demographic properties.
			double selfSimilarity = 0.0;
			double prefCount = 0.0;
			double totalSelfSimilarity= 0.0;
			
			//This is where we should calculate the similarity of demographical properties of users. 
			//However there is no demographical properties of users at the moment due to privacy restrictions!!
			
			//PREFERENCE SIMILARITY : This is where preference similarity is calculated based on the "topic_interest" property.
			ResultSet resultsPref = prefQE.execSelect();
			while(resultsPref.hasNext())
			{
				QuerySolution resultPrefs = resultsPref.next();
				RDFNode o1 = resultPrefs.get("o");
				//This count must be based on Person1 because of personal similarity calculation
				prefCount++;
				//PreferenceSimilarity must be calculated for each preference so it has to be initialized here.
				double onePreferenceSimilarity = 0.0;
				double preferenceSimilarity = 0.0;
				double parentSimilarity = 0.0;
				ResultSet resultsPref2 = prefQE2.execSelect();
				double prefCount2 = 0.0;
				while(resultsPref2.hasNext())
				{
					prefCount2++;
					QuerySolution resultPrefs2 = resultsPref2.next();
					RDFNode o2 = resultPrefs2.get("o");
					//Check if this is calculated before? preferencesimilarityvalues
					java.sql.Statement st2 = db.getCon().createStatement();
					java.sql.ResultSet similarityValueResultSet = st2.executeQuery("SELECT similarityValue FROM preferencesimilarityvalues WHERE preference1URI='"+
						o1.toString()+"' AND preference2URI='"+o2.toString()+"'");
					if(similarityValueResultSet.next())
					{
						 //It has been calculated before
						 Double simValue = similarityValueResultSet.getDouble("similarityValue");
						 //This has not been normalized!!!
						 onePreferenceSimilarity += simValue;
					}else{
							//They have a same preference
							if(o1.toString().equals(o2.toString()))
							{
								//Same Preference
								//This is where similarity calculated
								selfSimilarity = selfSimilarity+1;
								/*
								System.out.println("<" + s1 +"> and <"+s2+"> have self similarity "+selfSimilarity+""
										+ " based on "+o1.toString()+" and "+o2.toString());
								*/
							}else{
								//Get the similarity values based on Cosinus Similarity of two preferences
								double[] cosinusSim = getCosinusSimilarity(o1, o2);
								preferenceSimilarity = cosinusSim[0];
								/*
								out.println("<" + s1 +"> and <"+s2+"> have preference similarity "+selfSimilarity+""
										+ " based on "+o1.toString()+" and "+o2.toString());
								*/	
										
								//PREFERENCE PARENT SIMILARITY
								//Compare the parents
								ResultSet s1Parents = getParents(o1);
								ResultSet s2Parents = getParents(o2);
								if(s1Parents.equals(null)||s2Parents.equals(null))
								{
									//There are no parents or at least one of them is null
									parentSimilarity = 0.0;
									
								}else{
									//Similar ones must be compared with parents and self
									double prefParentSimilarity = 0.0;
									int parentMatchCount = 0;
									while(s1Parents.hasNext())
									{
										//Get the next parent of the first person's preference
										QuerySolution s1ParentsList =  s1Parents.next();
										RDFNode s1Parent = s1ParentsList.get("o");
										//This has to be done here because parent similarity is also personal.
										parentMatchCount++;
										while(s2Parents.hasNext())
										{
											
											//Get the next parent of the second person's preference
											QuerySolution s2ParentsList =  s2Parents.next();
											RDFNode s2Parent = s2ParentsList.get("o");
											//Check if this is calculated before? metapreferencesimilarityvalues
											java.sql.Statement st3 = db.getCon().createStatement();
											try{
												java.sql.ResultSet metasimilarityValueResultSet = st3.executeQuery("SELECT similarityValue FROM metapreferencesimilarityvalues WHERE metapreference1URI='"+
													s1Parent.toString()+"' AND metapreference2URI='"+s2Parent.toString()+"'");
												if(metasimilarityValueResultSet.next())
												{
													 //It has been calculated before
													 Double simValue = metasimilarityValueResultSet.getDouble("similarityValue");
													 prefParentSimilarity += simValue;
												}else{
												 	//Compare the parents
												 	if(s1Parent.toString().equals(s2Parent.toString()))
												 	{
												 		//Parents are equal
												 		//This is where similarity calculated
												 		prefParentSimilarity = prefParentSimilarity+1;
												 		try{
													 		java.sql.Statement st4 = db.getCon().createStatement();
													 		st4.executeUpdate("INSERT INTO metapreferencesimilarityvalues (metapreference1URI, metapreference2URI, similarityValue) VALUES ('"+
																	s1Parent.toString()+"','"+s2Parent.toString()+"',"+1.0+")");
												 		}catch(SQLException se){
															System.out.println("Meta preference sql error"+se.toString());
														}
												 		/*
														System.out.println("<" + s1 +"> and <"+s2+"> have preference parent similarity "+prefParentSimilarity+""
															+ " based on "+o1.toString()+"with "+s1Parent.toString()+" and "+o2.toString()+" with "+s2Parent.toString());
												 		 */
												 	}else{
												 		//Get the similarity values based on Cosinus Similarity of parents
												 		double[] cosinusSimParent = getCosinusSimilarity(s1Parent, s2Parent);
												 		prefParentSimilarity = prefParentSimilarity+cosinusSimParent[0];
												 		//out.println("Similarity between "+o1.toString()+" and "+o2.toString()+" is "+onePreferenceSimilarity+"with preference similarity as "+preferenceSimilarity+" and parent similarity as "+parentSimilarity+" with preference count is "+prefCount2+" for preference "+prefCount);
												 		try{
													 		java.sql.Statement st4 = db.getCon().createStatement();
													 		st4.executeUpdate("INSERT INTO metapreferencesimilarityvalues (metapreference1URI, metapreference2URI, similarityValue) VALUES ('"+
																	s1Parent.toString()+"','"+s2Parent.toString()+"',"+cosinusSimParent[0]+")");
												 		}catch(SQLException se)
												 		{
												 			System.out.println("Meta preference with calculation sql error"+se.toString());
												 		}														 		}
												 		/*
														System.out.println("<" + s1 +"> and <"+s2+"> have preference parent similarity "+prefParentSimilarity+""
															+ " based on "+o1.toString()+"with "+s1Parent.toString()+" and "+o2.toString()+" with "+s2Parent.toString());
												 		 */
												}
											}catch(SQLException se){
												System.out.println(se.toString());
											}
											
										}
									}
									
									parentSimilarity = prefParentSimilarity/parentMatchCount;
								}
								try{
									//Save parent similarity values for preference1 and preference2
									java.sql.Statement st5 = db.getCon().createStatement();
									st5.executeUpdate("INSERT INTO parentsimilarityvalues (preference1URI, preference2URI, similarityValue) VALUES ('"+
												o1.toString()+"','"+o2.toString()+"',"+parentSimilarity+")");
									
									//Save basic preference similarity values for preference1 and preference2
									java.sql.Statement st6 = db.getCon().createStatement();
									st6.executeUpdate("INSERT INTO basicpreferencesimilarityvalues (preference1URI, preference2URI, similarityValue) VALUES ('"+
												o1.toString()+"','"+o2.toString()+"',"+preferenceSimilarity+")");
									
									//This is where preference similarity based on preference cosinus and parent similarity values.
									double otherPreferenceSimilarity = (preferenceSimilarity * 0.7 + parentSimilarity * 0.3);
									onePreferenceSimilarity += (preferenceSimilarity * 0.7 + parentSimilarity * 0.3);	
									//out.println("Similarity between "+o1.toString()+" and "+o2.toString()+" is "+onePreferenceSimilarity+"with preference similarity as "+preferenceSimilarity+" and parent similarity as "+parentSimilarity+" with preference count is "+prefCount2+" for preference "+prefCount);
								
									java.sql.Statement st7 = db.getCon().createStatement();
									st7.executeUpdate("INSERT INTO preferencesimilarityvalues (preference1URI, preference2URI, similarityValue) VALUES ('"+
												o1.toString()+"','"+o2.toString()+"',"+otherPreferenceSimilarity+")");
								}catch(SQLException se)
								{
									System.out.println("SQL error in preference : "+se.toString());
								}
									//out.println("1 row affected") 
							}
					}
				} 
				selfSimilarity += onePreferenceSimilarity/prefCount2; 
				//out.println("Total Similarity for "+o1.toString()+" is "+selfSimilarity+" with preference count is "+prefCount);
			}
			//Check if there is any preference?
			if(prefCount != 0)
				totalSelfSimilarity = selfSimilarity/prefCount; 
			else 
				totalSelfSimilarity = 0.0;
			//Preference based similarity value is added.
			SimilarityPair simP1 = new SimilarityPair(firstPerson,secondPerson,totalSelfSimilarity);
			similarityValues.add(simP1);
			//st.executeUpdate("INSERT INTO preference_similarity (uid1,uid2, simValue) VALUES ('"+
				//	simP1.getPerson1()+"','"+simP1.getPerson2()+"',"+simP1.getSimilarityValue()+")");
			//out.println("1 row affected");
			//System.out.println("<" + firstPerson +"> and <"+secondPerson+"> are "+simP1.getSimilarityValue()+" similar.");
			return totalSelfSimilarity;
	}
	public double calculatePersonalSimilaritySaveOptionWithMetaAndQueryConnectionChecking(String firstPerson, String secondPerson) throws SQLException, ParseException, IOException, JSONException 
		{
			System.out.println("Semantic Similarity Of "+firstPerson+" and "+secondPerson);
			double totalSelfSimilarity= 0.0;
			double samePreferenceCount = 0.0;
			double person1PreferenceCount = 0.0;
			//double person2PreferenceCount = 0.0;
			
			Property subject = model.getProperty(SIM_NS+"subject");
			Property object = model.getProperty(SIM_NS+"object");
			Property weight = model.getProperty(SIM_NS+"weight");
			Property method = model.getProperty(SIM_NS+"method");
			Resource associationClass = model.getResource(SIM_NS+"Association");
			Resource preferenceSimilarityMethod = model.getResource(SIM_NS+"PreferenceSimilarity");
			Resource cosinusSimilarityMethod = model.getResource(SIM_NS+"CosinusSimilarity");
			
			//If two people are the same person
			if(firstPerson.equals(secondPerson))
			{
				//They are the same person
				SimilarityPair simP1 = new SimilarityPair(firstPerson,secondPerson,1.0);
				similarityValues.add(simP1);
				return 1.0;
			}
	
			//Get Same Preferences
			String prefSameQueryString = "SELECT (COUNT(DISTINCT ?pref1) AS ?SamePreferenceCount) WHERE{\n" + 
					"<"+firstPerson+"> foaf:topic_interest ?pref1.\n" + 
					"<"+secondPerson+"> foaf:topic_interest ?pref2.\n" + 
					"  FILTER(?pref1 = ?pref2)\n" + 
					"  }" ;
			AGQuery prefSparql2 = AGQueryFactory.create(prefSameQueryString);
			QueryExecution prefQE2 = AGQueryExecutionFactory.create(prefSparql2, model);
			ResultSet samePrefCountResult = prefQE2.execSelect();
			if(samePrefCountResult.hasNext())
			{
				String samePreferenceCountString = samePrefCountResult.next().get("SamePreferenceCount").toString();
				samePreferenceCountString = samePreferenceCountString.substring(0, samePreferenceCountString.length()-42);
				samePreferenceCount = Double.parseDouble(samePreferenceCountString);
			}
			
			//Get Preference Count of First Person and Second Person
			String prefCountQueryString = "SELECT (COUNT(DISTINCT ?pref1) AS ?preferenceCountPerson1) (COUNT(DISTINCT ?pref2) AS ?preferenceCountPerson2)  WHERE{\n" + 
					"<"+firstPerson+"> foaf:topic_interest ?pref1.\n" + 
					"<"+secondPerson+"> foaf:topic_interest ?pref2.\n" + 
					"	FILTER(?pref1 != ?pref2)\n" + 
					"  }	" ;
			AGQuery prefSparql3 = AGQueryFactory.create(prefCountQueryString);
			QueryExecution prefQE3 = AGQueryExecutionFactory.create(prefSparql3, model);
			ResultSet prefCountResult = prefQE3.execSelect();
			if(prefCountResult.hasNext())
			{
				QuerySolution countQuerySolution = prefCountResult.next();
				String person1PreferenceCountString = countQuerySolution.get("preferenceCountPerson1").toString();
				person1PreferenceCountString = person1PreferenceCountString.substring(0, person1PreferenceCountString.length()-42);
				person1PreferenceCount = Double.parseDouble(person1PreferenceCountString);
				//person2PreferenceCount = Double.parseDouble(countQuerySolution.get("preferenceCountPerson2").toString());
			}
			
			//SELF SIMILARITY : This is where self similarity is calculated based on the demographic properties.
	
			//This is where we should calculate the similarity of demographical properties of users. 
			//However there is no demographical properties of users at the moment due to privacy restrictions.
			
			//PREFERENCE SIMILARITY : This is where preference similarity is calculated based on the "topic_interest" property.
			//Get Different Preferences
	//		String prefDifferentQueryString = "SELECT ?pref1 ?pref2 WHERE{\n" + 
	//				"<"+firstPerson+"> foaf:topic_interest ?pref1.\n" + 
	//				"<"+secondPerson+"> foaf:topic_interest ?pref2.\n" +  
	//				"  }" ;
			//This query needs to be handled like this because it is a necessity to check the owl:sameAs preferences of foaf:person
			String prefDifferentQueryString = "SELECT DISTINCT ?pref1 ?pref2 WHERE{\n" + 
					"  	{<"+firstPerson+"> foaf:topic_interest ?pref1.\n" + 
					"  	<"+secondPerson+"> foaf:topic_interest ?pref2.\n" + 
					"	}UNION{\n" + 
					"      <"+firstPerson+"> foaf:topic_interest ?pref11.\n" + 
					"      ?pref11 owl:sameAs ?pref1.\n" + 
					"      <"+secondPerson+"> foaf:topic_interest ?pref22.\n" + 
					"      ?pref22 owl:sameAs ?pref2.\n" + 
					"      }UNION{\n" + 
					"      <"+firstPerson+"> foaf:topic_interest ?pref11.\n" + 
					"      ?pref11 owl:sameAs ?pref1.\n" + 
					"      <"+secondPerson+"> foaf:topic_interest ?pref2.\n" + 
					"      }UNION{\n" + 
					"      <"+firstPerson+"> foaf:topic_interest ?pref1.\n" + 
					"      <"+secondPerson+"> foaf:topic_interest ?pref22.\n" + 
					"      ?pref22 owl:sameAs ?pref2.\n" + 
					"      }\n" + 
					"  }" ;
			AGQuery prefSparql = AGQueryFactory.create(prefDifferentQueryString);
			QueryExecution prefQE = AGQueryExecutionFactory.create(prefSparql, model);
			ResultSet resultsPref = prefQE.execSelect();
			double onePreferenceSimilarity = 0.0;
			while(resultsPref.hasNext())
			{
				QuerySolution resultPrefs = resultsPref.next();
				RDFNode pref1 = resultPrefs.get("pref1");
				RDFNode pref2 = resultPrefs.get("pref2");
				System.out.println("Preference Similarity value is "+onePreferenceSimilarity);
				System.out.println("Preference Similarity of "+pref1+" and "+pref2);
				if(!pref1.equals(pref2))
				{	
					//PreferenceSimilarity must be calculated for each preference so it has to be initialized here.
					double preferenceSimilarity1 = 0.0;
					//double preferenceSimilarity2 = 0.0;
					double parentSimilarity = 0.0;
		
					//If there is a similarity among two preference discard the calculation
					String preferenceASKQueryString = "ASK {" + 
							"<http://purl.org/ontology/similarity/"+pref1+pref2+"> "
							+ "<"+method+"> <http://purl.org/ontology/similarity/PreferenceSimilarityOf"+pref1+pref2+">}";
					
					AGQuery askSparql = AGQueryFactory.create(preferenceASKQueryString);
					QueryExecution askQE = AGQueryExecutionFactory.create(askSparql, model);
					if(askQE.execAsk())
					{
						//If there is already similarity calculation among these two preferences
						//Get Similarity Value of Two Preferences
						String prefSimQueryString = "PREFIX sim:<http://purl.org/ontology/similarity/>"
								+ "SELECT ?simValue WHERE { \n" + 
								"			<http://purl.org/ontology/similarity/PreferenceSimilarityOf"+pref1+pref2+"> sim:weight ?simValue." + 
								"}" ;
						AGQuery prefSimSparql = AGQueryFactory.create(prefSimQueryString);
						QueryExecution prefSimQE = AGQueryExecutionFactory.create(prefSimSparql, model);
						ResultSet simValueResult = prefSimQE.execSelect();
						if(simValueResult.hasNext())
						{
							String onePreferenceSimilarityString = simValueResult.next().get("simValue").toString();
							onePreferenceSimilarityString = onePreferenceSimilarityString.substring(0, onePreferenceSimilarityString.length()-41);
							onePreferenceSimilarity += Double.parseDouble(onePreferenceSimilarityString);
							System.out.println("Preference Similarity between "+pref1+" and "+pref2+" value "+onePreferenceSimilarityString+" is added");
						}	
					}
					else
					{
						//Check these two preferences are connected in TBOX
						if(checkPreferencesConnectionWithTBOXCheck(pref1.toString(),pref2.toString()))
						{
							//Get the similarity values based on Cosinus Similarity of two preferences
							//If there is a similarity among two preference discard the calculation
							String cosinusASKQueryString = "ASK {" + 
									"<http://purl.org/ontology/similarity/"+pref1+pref2+"> "
									+ "<"+method+"> <http://purl.org/ontology/similarity/CosinusSimilarityOf"+pref1+pref2+">}";
							
							AGQuery askCosinusSparql = AGQueryFactory.create(cosinusASKQueryString);
							QueryExecution askCosinusQE = AGQueryExecutionFactory.create(askCosinusSparql, model);
							if(!askCosinusQE.execAsk())
							{
								double[] cosinusSim = getCosinusSimilarityWithQuery(pref1, pref2);
								preferenceSimilarity1 = cosinusSim[0];
								//Creation of similarity constructs for similarity representation
								Resource similarity1Preference = model.createResource("http://purl.org/ontology/similarity/"+pref1+pref2);
								model.add(similarity1Preference, RDF.type,associationClass);
								model.add(similarity1Preference,subject,pref1);
								model.add(similarity1Preference,object,pref2);
								
								Resource similarityPreference1Ind = model.createResource("http://purl.org/ontology/similarity/CosinusSimilarityOf"+pref1+pref2);
								model.add(similarityPreference1Ind, RDF.type, cosinusSimilarityMethod);
								model.add(similarity1Preference,method,similarityPreference1Ind);
								model.add(similarityPreference1Ind,weight,model.createTypedLiteral(new Double(preferenceSimilarity1)));
							}else {
								String cosinusSimQueryString = "PREFIX sim:<http://purl.org/ontology/similarity/>"
										+ "SELECT ?simValue WHERE { \n" + 
										"			<http://purl.org/ontology/similarity/CosinusSimilarityOf"+pref1+pref2+"> sim:weight ?simValue." + 
										"}" ;
								AGQuery cosinusSimSparql = AGQueryFactory.create(cosinusSimQueryString);
								QueryExecution cosinusSimQE = AGQueryExecutionFactory.create(cosinusSimSparql, model);
								ResultSet simValueResult = cosinusSimQE.execSelect();
								if(simValueResult.hasNext())
								{
									String onePreferenceSimilarityString = simValueResult.next().get("simValue").toString();
									onePreferenceSimilarityString = onePreferenceSimilarityString.substring(0, onePreferenceSimilarityString.length()-41);
									preferenceSimilarity1 = Double.parseDouble(onePreferenceSimilarityString);
								}	
							}
							//Todo:Preference Similarity is personal or not?
							//preferenceSimilarity2 = cosinusSim[1];
							
							//PREFERENCE PARENT SIMILARITY
							//Compare the parents
							ResultSet s1Parents = getParents(pref1);
							ResultSet s2Parents = getParents(pref2);
							if(s1Parents.equals(null)||s2Parents.equals(null))
							{
								//There are no parents or at least one of them is null
								parentSimilarity = 0.0;			
							}else{
								parentSimilarity = getParentSimilaritywithQuery(pref1,pref2);
							}
							//Creation of similarity constructs for similarity representation
							Resource similarity1Preference = model.createResource("http://purl.org/ontology/similarity/"+pref1+pref2);
							model.add(similarity1Preference, RDF.type,associationClass);
							model.add(similarity1Preference,subject,pref1);
							model.add(similarity1Preference,object,pref2);
							
							Resource similarityPreference1Ind = model.createResource("http://purl.org/ontology/similarity/PreferenceSimilarityOf"+pref1+pref2);
							model.add(similarityPreference1Ind, RDF.type, preferenceSimilarityMethod);
							model.add(similarity1Preference,method,similarityPreference1Ind);
							
							//This is where preference similarity based on preference cosinus and parent similarity values.
							double otherPreferenceSimilarity = (preferenceSimilarity1 * 0.7 + parentSimilarity * 0.3);
							//Preference based similarity value is added.
							model.add(similarityPreference1Ind,weight,model.createTypedLiteral(new Double(otherPreferenceSimilarity)));
							onePreferenceSimilarity += otherPreferenceSimilarity;
						}else {
							//These two preferences are not connected.There is nothing to be done at this moment.
						}
					} 
				}else {
					//preferences are the same.It has calculated before.
				}
			}
			//Check if there is any preference?
			if(onePreferenceSimilarity != 0)
				totalSelfSimilarity = (onePreferenceSimilarity+samePreferenceCount)/person1PreferenceCount; 
			else 
				totalSelfSimilarity = 0.0;
			//Preference based similarity value is added.
			SimilarityPair simP1 = new SimilarityPair(firstPerson,secondPerson,totalSelfSimilarity);
			similarityValues.add(simP1);
			return totalSelfSimilarity;
		}
	protected void calculateSimilarityRandomUser(int limit) {
			
			try {
				//Get 10 random Person
				//String queryString = "SELECT ?s WHERE {?s rdf:type <"+FOAF_NS+"Person>.}";
				String queryString = "SELECT ?s  WHERE {"
	                    +"?s rdf:type foaf:Person.}"
	                    + "LIMIT "+limit;
				AGQuery sparql = AGQueryFactory.create(queryString);
				QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
				try {
					ResultSet results = qe.execSelect();
					//For each person
					while (results.hasNext()) 
					{
						QuerySolution result = results.next();
						RDFNode s1 = result.get("s");
						String firstPerson = s1.toString();
						QueryExecution qe2 = AGQueryExecutionFactory.create(sparql, model);
						
						try{
							//Get the other people to calculate similarity
							ResultSet results2 = qe2.execSelect();
							while(results2.hasNext())
							{
								QuerySolution result2 = results2.next();
								RDFNode s2 = result2.get("s");
								String secondPerson = s2.toString();
								//Check if this is calculated before? preference_similarity
								 java.sql.Statement st2 = db.getCon().createStatement();
								 java.sql.ResultSet similarityValueResultSet = st2.executeQuery("SELECT simValue FROM preference_similarity WHERE uid1='"+
									firstPerson+"' AND uid2='"+secondPerson+"'");
								 if(similarityValueResultSet.next())
								 {
									 //It has been calculated before
									 double simValue = similarityValueResultSet.getDouble("simValue");
									 String sqlSentence = "INSERT INTO personal_similarity_rndm_"+limit+" (uid1,uid2,simValue) VALUES ('"+
												s1.toString()+"','"+s2.toString()+"',"+simValue+")";
											st.executeUpdate(sqlSentence);
								 }else{
									double simValue = calculatePersonalSimilaritySaveOptionWithMeta(firstPerson, secondPerson);
									if(simValue == -1)
									{
										System.out.print("Error in Calculation");
									}else{
										String sqlSentence = "INSERT INTO personal_similarity_rndm_"+limit+" (uid1,uid2,simValue) VALUES ('"+
											s1.toString()+"','"+s2.toString()+"',"+simValue+")";
										st.executeUpdate(sqlSentence);
									}
								 }
							}
						}catch(Exception e){
							System.out.println(e.toString());
							
						}
					}
				} finally {
					qe.close();
				}
			} finally {
				model.close();
			}
			
			return;
			
		}
	protected void calculateSimilarityPopularUser(int limit) {
			try {
				//Get 10 random Person
				//String queryString = "SELECT ?s WHERE {?s rdf:type <"+FOAF_NS+"Person>.}";
				//Get all Person DESC by preference count with limit
				String queryString = "SELECT ?s (COUNT(?s) as ?preference) WHERE {{?s foafnew:knows ?o."
	                    +" ?s rdf:type foaf:Person.}"
	                    +" UNION{"
	                    +" ?o foafnew:knows ?k."
	                    +" ?o rdf:type foaf:Person.}}"
	                    +" GROUP BY ?s "
	                    +" ORDER BY DESC (?preference)"
	                    + "LIMIT "+limit;
				AGQuery sparql = AGQueryFactory.create(queryString);
				QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
				try {
					ResultSet results = qe.execSelect();
					//For each person
					while (results.hasNext()) 
					{
						QuerySolution result = results.next();
						RDFNode s1 = result.get("s");
						String firstPerson = s1.toString();
						QueryExecution qe2 = AGQueryExecutionFactory.create(sparql, model);
						
						try{
							//Get the other people to calculate similarity
							ResultSet results2 = qe2.execSelect();
							while(results2.hasNext())
							{
								QuerySolution result2 = results2.next();
								RDFNode s2 = result2.get("s");
								String secondPerson = s2.toString();
								//Check if this is calculated before? preference_similarity
								 java.sql.Statement st2 = db.getCon().createStatement();
								 java.sql.ResultSet similarityValueResultSet = st2.executeQuery("SELECT simValue FROM preference_similarity WHERE uid1='"+
									firstPerson+"' AND uid2='"+secondPerson+"'");
								 if(similarityValueResultSet.next())
								 {
									 //It has been calculated before add new table
									 double simValue = similarityValueResultSet.getDouble("simValue");
									 String sqlSentence = "INSERT INTO personal_similarity_pplr_"+limit+" (uid1,uid2,simValue) VALUES ('"+
												s1.toString()+"','"+s2.toString()+"',"+simValue+")";
											st.executeUpdate(sqlSentence);
								 }else{
									double simValue = calculatePersonalSimilaritySaveOptionWithMeta(firstPerson, secondPerson);
									if(simValue == -1)
									{
										System.out.print("Error in Calculation");
									}else{
										String sqlSentence = "INSERT INTO personal_similarity_pplr_"+limit+" (uid1,uid2,simValue) VALUES ('"+
											s1.toString()+"','"+s2.toString()+"',"+simValue+")";
										st.executeUpdate(sqlSentence);
									}
								 }
							}
						}catch(Exception e){
							System.out.println(e.toString());
							
						}
					}
				} finally {
					qe.close();
				}
			} finally {
				model.close();
			}
			
			return;
			
		}
	protected void calculateSimilarityPreferencedUser(int limit) {
			try {
				//Get all Person DESC by preference count with limit
				String queryString = "select ?s (COUNT(?o) AS ?preference) WHERE {{?s <http://semantic.ege.edu.tr/Ontology/foaf_proje.owl/topic_interest> ?o."
						+ "?s rdf:type <http://xmlns.com/foaf/0.1/Person>.}UNION{?s <http://xmlns.com/foaf/0.1/topic_interest> ?o."
						+ "?s rdf:type <http://xmlns.com/foaf/0.1/Person>.}}"
						+ "GROUP BY ?s "
						+ "ORDER BY DESC(?preference)"
	                    + "LIMIT "+limit;
				AGQuery sparql = AGQueryFactory.create(queryString);
				QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
				try {
					ResultSet results = qe.execSelect();
					//For each person
					while (results.hasNext()) 
					{
						QuerySolution result = results.next();
						RDFNode s1 = result.get("s");
						String firstPerson = s1.toString();
						QueryExecution qe2 = AGQueryExecutionFactory.create(sparql, model);
						
						try{
							//Get the other people to calculate similarity
							ResultSet results2 = qe2.execSelect();
							while(results2.hasNext())
							{
								QuerySolution result2 = results2.next();
								RDFNode s2 = result2.get("s");
								String secondPerson = s2.toString();
								//Check if this is calculated before? preference_similarity
								 java.sql.Statement st2 = db.getCon().createStatement();
								 java.sql.ResultSet similarityValueResultSet = st2.executeQuery("SELECT simValue FROM preference_similarity WHERE uid1='"+
									firstPerson+"' AND uid2='"+secondPerson+"'");
								 if(similarityValueResultSet.next())
								 {
									 //It has been calculated before add new table
									 double simValue = similarityValueResultSet.getDouble("simValue");
									 String sqlSentence = "INSERT INTO personal_similarity_prfrnc_"+limit+" (uid1,uid2,simValue) VALUES ('"+
												s1.toString()+"','"+s2.toString()+"',"+simValue+")";
											st.executeUpdate(sqlSentence);
								 }else{
									double simValue = calculatePersonalSimilaritySaveOptionWithMeta(firstPerson, secondPerson);
									if(simValue == -1)
									{
										System.out.print("Error in Calculation");
									}else{
										String sqlSentence = "INSERT INTO personal_similarity_prfrnc_"+limit+" (uid1,uid2,simValue) VALUES ('"+
											s1.toString()+"','"+s2.toString()+"',"+simValue+")";
										st.executeUpdate(sqlSentence);
									}
								 }
							}
						}catch(Exception e){
							System.out.println(e.toString());
							
						}
					}
				} finally {
					qe.close();
				}
			} finally {
				model.close();
			}
			
			return;
		}
	protected void calculateSimilarityPreferencedUserwithQuery() {
		//Property subject = model.getProperty(SIM_NS+"subject");
		//Property object = model.getProperty(SIM_NS+"object");
		Property weight = model.getProperty(SIM_NS+"weight");
		Property method = model.getProperty(SIM_NS+"method");
		Resource similarityClass = model.getResource(SIM_NS+"Similarity");
		//Resource AssociationClass = model.getResource(SIM_NS+"Association");
		Resource semanticSimilarity = model.getResource(SIM_NS+"SemanticSimilarity");
		model.add(semanticSimilarity,RDF.type,similarityClass);
		try {
			//Get all Person by preference preferred limit
			/*String queryString = "SELECT DISTINCT ?s  WHERE\n" + 
					"{\n" + 
					"  ?s foaf:topic_interest ?o.\n" + 
					"\n" + 
					"  {\n" + 
					"    SELECT ?s WHERE{\n" + 
					"     ?s foaf:topic_interest ?o.\n" + 
					"     {\n" + 
					"       SELECT ?o WHERE \n" + 
					"          {\n" + 
					"          ?s <http://xmlns.com/foaf/0.1/topic_interest> ?o.\n" + 
					"          }\n" + 
					"        GROUP BY ?o\n" + 
					"        HAVING (COUNT(?s) > 1)\n" + 
					"      }\n" + 
					"     }\n" + 
					"  GROUP BY ?s\n" + 
					"  HAVING (COUNT(?o) < 50)\n" + 
					"           ORDER BY DESC(COUNT(?o))\n" + 
					"  }\n" + 
					"}";*/
			String queryString = "SELECT DISTINCT ?s WHERE{\n" + 
					"  		?s foaf:topic_interest ?p\n" + 
					"	{\n" + 
					"  SELECT DISTINCT ?s WHERE{\n" + 
					"  		?s foaf:topic_interest ?p\n" + 
					"		{\n" + 
					"          SELECT DISTINCT ?s WHERE \n" + 
					"            {\n" + 
					"      		?s foaf:topic_interest ?p. \n" + 
					"      		}\n" + 
					"      		GROUP BY ?s \n" + 
					"      		HAVING (COUNT(?p)<5)\n" + 
					"      	}\n" + 
					"  }\n" + 
					"  GROUP BY ?s \n" + 
					"  HAVING (COUNT(?p)>3)\n" + 
					" }\n" + 
					"}\n";
//			String queryString ="SELECT ?s (COUNT(?o)as?oo) WHERE{\n" + 
//					"							?s foaf:topic_interest ?o. \n" + 
//					"					      } \n" + 
//					"					      \n" + 
//					"					  GROUP BY ?s \n" + 
//					"ORDER BY DESC (?oo) ";
			AGQuery sparql = AGQueryFactory.create(queryString);
			QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
			try {
				ResultSet results = qe.execSelect();
				//For each person
				while (results.hasNext()) 
				{
					QuerySolution result = results.next();
					RDFNode s1 = result.get("s");
					String person1 = s1.toString();
					AGQuery sparql2 = AGQueryFactory.create(queryString);
					QueryExecution qe2 = AGQueryExecutionFactory.create(sparql2, model);
					
					try{
						//Get the other people to calculate similarity
						ResultSet results2 = qe2.execSelect();
						while(results2.hasNext())
						{
							QuerySolution result2 = results2.next();
							RDFNode s2 = result2.get("s");
							String person2 = s2.toString();
							if(person1.toString().equals(person2.toString()))
							{

							}else{
								//If there is a semantic similarity among two people discard the calculation
								String pageQueryString = "ASK {" + 
										"<http://purl.org/ontology/similarity/"+person1+person2+"> "
												+ "<"+method+"> <http://purl.org/ontology/similarity/SemanticSimilarityOf"+person1+person2+">}";
								
								AGQuery askSparql = AGQueryFactory.create(pageQueryString);
								QueryExecution pageQE = AGQueryExecutionFactory.create(askSparql, model);
								if(pageQE.execAsk())
								{
									//There is nothing to be done.
								 }else{
									double simValue = calculatePersonalSimilaritySaveOptionWithMetaAndQueryConnectionChecking(person1, person2);
									if(simValue == -1)
									{
										System.out.print("Error in Calculation");
									}else{
										//Creation of similarity constructs for similarity representation
										Resource similarity1Individual = model.getResource("http://purl.org/ontology/similarity/"+person1+person2);
										//There is already a similarity among people no need to add triples for those
										/*model.add(similarity1Individual, RDF.type,association);
										model.add(similarity1Individual,subject,person1);
										model.add(similarity1Individual,object,person2);*/
										
										Resource similarity1SemanticIndividual = model.createResource("http://purl.org/ontology/similarity/SemanticSimilarityOf"+person1+person2);
										model.add(similarity1SemanticIndividual, RDF.type, semanticSimilarity);
										model.add(similarity1Individual,method,similarity1SemanticIndividual);
									
										//Preference based similarity value is added.
										model.add(similarity1SemanticIndividual,weight,model.createTypedLiteral(new Double(simValue)));
										//System.out.println("<" + person1 +"> and <"+person2+"> are "+similarity1Value+" similar in Basic Similarity..");
									}
								 }
							}
						}
					}catch(Exception e){
						System.out.println(e.toString());
						
					}
				}
			} finally {
				qe.close();
			}
		} finally {
			model.close();
		}
		
		return;
	}
	protected void calculateSimilarityPreferencedUserPearsonCorrelation(int limit) {
		try {
			//Get all Person DESC by preference count with limit
			String queryString = "select ?s (COUNT(?o) AS ?preference) WHERE {{?s <http://semantic.ege.edu.tr/Ontology/foaf_proje.owl/topic_interest> ?o."
					+ "?s rdf:type <http://xmlns.com/foaf/0.1/Person>.}UNION{?s <http://xmlns.com/foaf/0.1/topic_interest> ?o."
					+ "?s rdf:type <http://xmlns.com/foaf/0.1/Person>.}}"
					+ "GROUP BY ?s "
					+ "ORDER BY DESC(?preference)"
                    + "LIMIT "+limit;
			AGQuery sparql = AGQueryFactory.create(queryString);
			QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
			try {
				ResultSet results = qe.execSelect();
				//For each person
				while (results.hasNext()) 
				{
					QuerySolution result = results.next();
					RDFNode s1 = result.get("s");
					String firstPerson = s1.toString();
					QueryExecution qe2 = AGQueryExecutionFactory.create(sparql, model);
					
					try{
						//Get the other people to calculate similarity
						ResultSet results2 = qe2.execSelect();
						while(results2.hasNext())
						{
							QuerySolution result2 = results2.next();
							RDFNode s2 = result2.get("s");
							String secondPerson = s2.toString();
							//Check if this is calculated before? preference_similarity
							 java.sql.Statement st2 = db.getCon().createStatement();
							 java.sql.ResultSet similarityValueResultSet = st2.executeQuery("SELECT simValue FROM preference_similarity_pearson WHERE uid1='"+
								firstPerson+"' AND uid2='"+secondPerson+"'");
							 if(similarityValueResultSet.next())
							 {
								 //It has been calculated before add new table
								 double simValue = similarityValueResultSet.getDouble("simValue");
								 String sqlSentence = "INSERT INTO personal_similarity_prfrnc_pearson_"+limit+" (uid1,uid2,simValue) VALUES ('"+
											s1.toString()+"','"+s2.toString()+"',"+simValue+")";
										st.executeUpdate(sqlSentence);
							 }else{
								double simValue = calculatePersonalSimilaritySaveOptionWithMetaPearsonCorrelation(firstPerson, secondPerson);
								if(simValue == -1)
								{
									System.out.print("Error in Calculation");
								}else{
									String sqlSentence = "INSERT INTO personal_similarity_prfrnc_pearson_"+limit+" (uid1,uid2,simValue) VALUES ('"+
										s1.toString()+"','"+s2.toString()+"',"+simValue+")";
									st.executeUpdate(sqlSentence);
								}
							 }
						}
					}catch(Exception e){
						System.out.println(e.toString());
						
					}
				}
			} finally {
				qe.close();
			}
		} finally {
			model.close();
		}
		
		return;
	}
	protected void createUserItemMatrix()
	{
		try {
			//Get all Person
			String queryString = "select ?s (COUNT(?p) AS ?PreferenceCount) WHERE {\n" + 
					"                    						?s rdf:type foaf:Person.\n" + 
					"  											?s foaf:topic_interest ?p.\n" + 
					"                                           FILTER EXISTS {\n" + 
					"     											?s foaf:topic_interest ?preference.}\n" + 
					"                                            }\n" + 
					"GROUP BY ?s\n" + 
					"ORDER BY DESC (?PreferenceCount)\n" + 
					"";
			AGQuery sparql = AGQueryFactory.create(queryString);
			QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
			try {
				ResultSet results = qe.execSelect();
				String createSQLSentence = "CREATE TABLE UserItemMatrix (prefURL VARCHAR(155)";
				
				//For each person
				while (results.hasNext()) 
				{
					//substring(50)
					String personURL = results.next().get("s").toString().substring(50);
					createSQLSentence += ",person_"+personURL+" INT";
				}
				createSQLSentence += ")";
				st.executeUpdate(createSQLSentence);
			}catch(Exception e)
			{
				System.out.println(e.toString());
			}
			//Get all Preferences
			String queryStringPref = "SELECT ?p (COUNT(?person1) AS ?commonPreferencesCount)  WHERE{\n" + 
					"  	\n" + 
					"  	?person1 foaf:topic_interest ?p.\n" + 
					"\n" + 
					"}\n" + 
					"GROUP BY ?p\n" + 
					"ORDER BY DESC (?commonPreferencesCount)";
			AGQuery sparqlPref = AGQueryFactory.create(queryStringPref);
			QueryExecution qePref = AGQueryExecutionFactory.create(sparqlPref, model);
			try {
				ResultSet results = qePref.execSelect();
				//For each preference
				while (results.hasNext()) 
				{
					String preferenceURL = results.next().get("p").toString();
					String preferenceURLPrunning = preferenceURL.replaceAll("'", "");
					java.sql.Statement st2 = db.getCon().createStatement();
					java.sql.ResultSet preferenceTupleResultSet = st2.executeQuery("SELECT * FROM UserItemMatrix WHERE prefURL='"+preferenceURLPrunning+"'");
					if(!preferenceTupleResultSet.next())
					{
						
						String insertSQLSentence = "INSERT INTO UserItemMatrix VALUES (";
						insertSQLSentence += "'"+preferenceURLPrunning+"'";
						//Get all Person
						String insertPersonQueryString = "select ?s (COUNT(?p) AS ?PreferenceCount) WHERE {\n" + 
								"                    						?s rdf:type foaf:Person.\n" + 
								"  											?s foaf:topic_interest ?p.\n" + 
								"                                           FILTER EXISTS {\n" + 
								"     											?s foaf:topic_interest ?preference.}\n" + 
								"                                            }\n" + 
								"GROUP BY ?s\n" + 
								"ORDER BY DESC (?PreferenceCount)";
						AGQuery sparqlPrefPerson = AGQueryFactory.create(insertPersonQueryString);
						QueryExecution qePrefPerson = AGQueryExecutionFactory.create(sparqlPrefPerson, model);
						try {
							ResultSet resultsPrefPerson = qePrefPerson.execSelect();	
							//For each person create an ask query for preference is or not
							while (resultsPrefPerson.hasNext()) 
							{
								//substring(50)
								String personURL = resultsPrefPerson.next().get("s").toString();
								//ASK Query
								String preferencePersonQueryString = "ASK {" + 
										"<"+personURL+"> foaf:topic_interest <"+preferenceURL+">}";
								
								AGQuery askSparql = AGQueryFactory.create(preferencePersonQueryString);
								QueryExecution pageQE = AGQueryExecutionFactory.create(askSparql, model);
								if(!pageQE.execAsk())
								{
									insertSQLSentence += ",0";
								}else{
									insertSQLSentence += ",1";
								}
							}
						}catch(Exception e)
						{
							System.out.println(e.toString());
						}
						insertSQLSentence += ")";
						st.executeUpdate(insertSQLSentence);
					 }
				}
			}catch(Exception e)
			{
				System.out.println(e.toString());
			}
		}catch(Exception e)
		{
			System.out.println(e.toString());
		}
		return;
	}
	protected void createUserItemMatrixWithLimit()
	{
		try {
			//Get all Person
			String queryString = "SELECT DISTINCT ?s (COUNT(?o)AS?prefCount)WHERE\n" + 
					"{\n" + 
					"  ?s foaf:topic_interest ?o.\n" + 
					"\n" + 
					"  {\n" + 
					"    SELECT ?s WHERE{\n" + 
					"     ?s foaf:topic_interest ?o.\n" + 
					"     {\n" + 
					"       SELECT ?o WHERE \n" + 
					"          {\n" + 
					"          ?s <http://xmlns.com/foaf/0.1/topic_interest> ?o.\n" + 
					"          }\n" + 
					"        GROUP BY ?o\n" + 
					"        HAVING (COUNT(?s) > 1)\n" + 
					"      }\n" + 
					"     }\n" + 
					"  GROUP BY ?s\n" + 
					"  HAVING (COUNT(?o) > 1)\n" + 
					"  }\n" + 
					"\n" + 
					"}\n" + 
					"GROUP BY ?s\n" + 
					"ORDER BY DESC (?prefCount)";
			AGQuery sparql = AGQueryFactory.create(queryString);
			QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
			try {
				ResultSet results = qe.execSelect();
				String createSQLSentence = "CREATE TABLE UserItemMatrixWithLimit (prefURL VARCHAR(155)";
				
				//For each person
				while (results.hasNext()) 
				{
					//substring(50)
					String personURL = results.next().get("s").toString().substring(50);
					createSQLSentence += ",person_"+personURL+" INT";
				}
				createSQLSentence += ")";
				st.executeUpdate(createSQLSentence);
			}catch(Exception e)
			{
				System.out.println(e.toString());
			}
			//Get all Preferences
			String queryStringPref = "  SELECT ?o WHERE \n" + 
					"          {\n" + 
					"          ?s <http://xmlns.com/foaf/0.1/topic_interest> ?o.\n" + 
					"          }\n" + 
					"        GROUP BY ?o\n" + 
					"        HAVING (COUNT(?s) > 1)";
			AGQuery sparqlPref = AGQueryFactory.create(queryStringPref);
			QueryExecution qePref = AGQueryExecutionFactory.create(sparqlPref, model);
			try {
				ResultSet results = qePref.execSelect();
				//For each preference
				while (results.hasNext()) 
				{
					String preferenceURL = results.next().get("o").toString();
					String preferenceURLPrunning = preferenceURL.replaceAll("'", "");
					java.sql.Statement st2 = db.getCon().createStatement();
					java.sql.ResultSet preferenceTupleResultSet = st2.executeQuery("SELECT * FROM UserItemMatrixWithLimit WHERE prefURL='"+preferenceURLPrunning+"'");
					if(!preferenceTupleResultSet.next())
					{
						
						String insertSQLSentence = "INSERT INTO UserItemMatrixWithLimit VALUES (";
						insertSQLSentence += "'"+preferenceURLPrunning+"'";
						//Get all Person
						String insertPersonQueryString = "SELECT DISTINCT ?s (COUNT(?o)AS?prefCount)WHERE\n" + 
								"{\n" + 
								"  ?s foaf:topic_interest ?o.\n" + 
								"\n" + 
								"  {\n" + 
								"    SELECT ?s WHERE{\n" + 
								"     ?s foaf:topic_interest ?o.\n" + 
								"     {\n" + 
								"       SELECT ?o WHERE \n" + 
								"          {\n" + 
								"          ?s <http://xmlns.com/foaf/0.1/topic_interest> ?o.\n" + 
								"          }\n" + 
								"        GROUP BY ?o\n" + 
								"        HAVING (COUNT(?s) > 1)\n" + 
								"      }\n" + 
								"     }\n" + 
								"  GROUP BY ?s\n" + 
								"  HAVING (COUNT(?o) > 1)\n" + 
								"  }\n" + 
								"\n" + 
								"}\n" + 
								"GROUP BY ?s\n" + 
								"ORDER BY DESC (?prefCount)";
						AGQuery sparqlPrefPerson = AGQueryFactory.create(insertPersonQueryString);
						QueryExecution qePrefPerson = AGQueryExecutionFactory.create(sparqlPrefPerson, model);
						try {
							ResultSet resultsPrefPerson = qePrefPerson.execSelect();	
							//For each person create an ask query for preference is or not
							while (resultsPrefPerson.hasNext()) 
							{
								//substring(50)
								String personURL = resultsPrefPerson.next().get("s").toString();
								//ASK Query
								String preferencePersonQueryString = "ASK {" + 
										"<"+personURL+"> foaf:topic_interest <"+preferenceURL+">}";
								
								AGQuery askSparql = AGQueryFactory.create(preferencePersonQueryString);
								QueryExecution pageQE = AGQueryExecutionFactory.create(askSparql, model);
								if(!pageQE.execAsk())
								{
									insertSQLSentence += ",0";
								}else{
									insertSQLSentence += ",1";
								}
							}
						}catch(Exception e)
						{
							System.out.println(e.toString());
						}
						insertSQLSentence += ")";
						st.executeUpdate(insertSQLSentence);
					 }
				}
			}catch(Exception e)
			{
				System.out.println(e.toString());
			}
		}catch(Exception e)
		{
			System.out.println(e.toString());
		}
		return;
	}
	protected void createStatisticsForPreferencePersonRatio() {
		try {
			//To get the number limitations get the results
			String queryString = "SELECT (COUNT(?s) AS ?oCount)  WHERE \n" + 
					"		{\n" + 
					"      	?s <http://xmlns.com/foaf/0.1/topic_interest> ?o.\n" + 
					"    	}\n" + 
					"GROUP BY ?o\n" + 
					"HAVING (COUNT(?s) >0)\n" + 
					"ORDER BY DESC (?oCount)"+ 
					"LIMIT 1";
			AGQuery sparql = AGQueryFactory.create(queryString);
			QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
			ResultSet results = qe.execSelect();
			if(results.hasNext())
			{
				String personCountMaxString = results.next().get("oCount").toString();
				String stringArray = personCountMaxString.substring(0, personCountMaxString.length()-42);
				int personCountMaxForPreferences = Integer.parseInt(stringArray);
				for(int i = 0 ; i < personCountMaxForPreferences;i++)
				{
					String queryStringPerson = "SELECT  (COUNT(DISTINCT ?s) AS ?SS) WHERE{\n" + 
							"  ?s foaf:topic_interest ?o.\n" + 
							"  {\n" + 
							"SELECT DISTINCT ?o  WHERE \n" + 
							"		{\n" + 
							"      	?s <http://xmlns.com/foaf/0.1/topic_interest> ?o.\n" + 
							"    	}\n" + 
							"GROUP BY ?o\n" + 
							"HAVING (COUNT(?s) >"+i+")\n" + 
							"ORDER BY DESC (COUNT(?s))\n" + 
							"         }\n" + 
							"	}";
					String queryStringPref = "SELECT  (COUNT(DISTINCT ?o) AS ?SS) WHERE{\n" + 
							"  ?s foaf:topic_interest ?o.\n" + 
							"  {\n" + 
							"SELECT DISTINCT ?o  WHERE \n" + 
							"		{\n" + 
							"      	?s <http://xmlns.com/foaf/0.1/topic_interest> ?o.\n" + 
							"    	}\n" + 
							"GROUP BY ?o\n" + 
							"HAVING (COUNT(?s) >"+i+")\n" + 
							"ORDER BY DESC (COUNT(?s))\n" + 
							"         }\n" + 
							"	}";
					AGQuery sparql2 = AGQueryFactory.create(queryStringPerson);
					QueryExecution qe2 = AGQueryExecutionFactory.create(sparql2, model);
					ResultSet results2 = qe2.execSelect();
					String queryStringMetaPref = "SELECT  (COUNT(DISTINCT ?so) AS ?SS) WHERE{\n" + 
							"  ?s foaf:topic_interest ?o."
							+ "?o rdf:type ?so." + 
							"  {\n" + 
							"SELECT DISTINCT ?o  WHERE \n" + 
							"		{\n" + 
							"      	?s <http://xmlns.com/foaf/0.1/topic_interest> ?o.\n" + 
							"    	}\n" + 
							"GROUP BY ?o\n" + 
							"HAVING (COUNT(?s) >"+i+")\n" + 
							"ORDER BY DESC (COUNT(?s))\n" + 
							"         }\n" + 
							"	}";
					if(results2.hasNext())
					{
						String personCountString = results2.next().get("SS").toString();
						String stringArray2 = personCountString.substring(0, personCountString.length()-42);
						int personCountForPreferences = Integer.parseInt(stringArray2);
						AGQuery sparql3 = AGQueryFactory.create(queryStringPref);
						QueryExecution qe3 = AGQueryExecutionFactory.create(sparql3, model);
						ResultSet results3 = qe3.execSelect();
						if(results3.hasNext())
						{
							String prefCountString = results3.next().get("SS").toString();
							String stringArray3 = prefCountString.substring(0, prefCountString.length()-42);
							int prefCountForPreferences = Integer.parseInt(stringArray3);
							AGQuery sparql4 = AGQueryFactory.create(queryStringMetaPref);
							QueryExecution qe4 = AGQueryExecutionFactory.create(sparql4, model);
							ResultSet results4 = qe4.execSelect();
							if(results4.hasNext())
							{
								String prefMetaCountString = results4.next().get("SS").toString();
								String stringArray4 = prefMetaCountString.substring(0, prefMetaCountString.length()-42);
								int prefMetaCountForPreferences = Integer.parseInt(stringArray4);
								String insertSQLSentence = "INSERT INTO statistics_preference_person_ratio "
										+ "VALUES ("+personCountForPreferences+","+prefCountForPreferences+","+prefMetaCountForPreferences+","+i+")";
								st.executeUpdate(insertSQLSentence);
							}	
						}
					}
				}
			}else {
				System.out.println("There are no person for preference in repository");
			}
			
		}catch(Exception ex)
		{
			System.out.println(ex.toString());
		}
			
	}
	public boolean checkPreferencesConnection(String pref1String, String pref2String) {
		System.out.println("Checking "+pref1String+" and "+pref2String+" are connected");
		String body = "{\r\n" + 
        		"	\"from\": {\r\n" + 
        		"		\"id\": \""+pref1String+"\",\r\n" + 
        		"		\"ontologyName\": \"CPR\"\r\n" + 
        		"	},\r\n" + 
        		"	\"to\": {\r\n" + 
        		"		\"id\": \""+pref2String+"\",\r\n" + 
        		"		\"ontologyName\": \"CPR\"\r\n" + 
        		"	}\r\n" + 
        		"}";
        StringEntity bodyEntity;
        HttpEntity entity2;
		try {
			bodyEntity = new StringEntity(body);
			httpPost4Neo4j.setEntity(bodyEntity);
			if(pref1String.equals("http://www.ontologydesignpatterns.org/ont/dul/DUL.owl#SocialPerson")||pref2String.equals("http://www.ontologydesignpatterns.org/ont/dul/DUL.owl#SocialPerson"))
			{
				//FAIL Safe 
				System.out.println("There is an error here");
			}
			//Query Neo4j service with the right preferences
	        CloseableHttpResponse response4Neo4j = httpclient.execute(httpPost4Neo4j);
	      //System.out.println(response4Neo4j.getStatusLine());
            entity2 = response4Neo4j.getEntity();
            // do something useful with the response body
            //System.out.println(entity2);
            if (entity2 != null) {
                String retSrc = EntityUtils.toString(entity2); 
                //System.out.println(retSrc);
                // parsing JSON
            	JSONObject result = new JSONObject(retSrc); //Convert String to JSON Object
                JSONArray tokenList = result.getJSONArray("path");
                //JSONObject oj = tokenList.getJSONObject(0);
                //This is how you will print full path of the given two preferences
                if(tokenList == null||tokenList.equals(null)||tokenList.length()==0) return false;
                for(int i = 0; i < tokenList.length();i++)
                {
                	JSONObject nextToken = tokenList.getJSONObject(i);
                	//Get Subject
                	JSONObject subject = nextToken.getJSONObject("subject");
                	String subjectValue = subject.getString("id");
                	//Get Predicate
                	JSONObject predicate = nextToken.getJSONObject("predicate");
                	String predicateValue = predicate.getString("id");
                	//Get Object
                	JSONObject object = nextToken.getJSONObject("object");
                	String objectValue = object.getString("id");
                	if(subjectValue.equals("")||predicateValue.equals("")||objectValue.equals(""))
                		return false;
                	//System.out.println(body);
                }
            }
             // and ensure it is fully consumed
                EntityUtils.consume(entity2);
		} catch (JSONException e) {
			//e.printStackTrace();
			System.out.println("There is an Exception while checking connection between "+pref1String+" and "+pref2String);
			
			return false;
		} catch (IOException e) {
			e.printStackTrace();
			return false;
		}finally {
			
		}
		return true;
	}
	public boolean checkPreferencesConnectionWithTBOXCheck(String pref1String, String pref2String) {
		//First check these are TBOX or ABOX
		String pageQueryString = "ASK { <"+pref1String+"> rdf:type owl:Class}";
		AGQuery askSparql = AGQueryFactory.create(pageQueryString);
		QueryExecution pageQE = AGQueryExecutionFactory.create(askSparql, model);
		if(pageQE.execAsk())
		{
			//pref1String is a TBOX
			String pageQueryString2 = "ASK { <"+pref2String+"> rdf:type owl:Class}";
			AGQuery askSparql2 = AGQueryFactory.create(pageQueryString2);
			QueryExecution pageQE2 = AGQueryExecutionFactory.create(askSparql2, model);
			if(pageQE2.execAsk())
			{
				//They are both TBOX
				try {
					return checkPreferencesConnection(pref1String, pref2String);
				} catch (ParseException e) {
					//e.printStackTrace();
				}
			}
			//pref1String is TBOX, pref2String is ABOX
			//Check TBOX for each superclass of pref2String
			String queryString = "SELECT ?o WHERE {<"+ pref2String +"> rdf:type|rdfs:subClassOf ?o.  FILTER(!regex(str(?o),\"^http://www.wikidata.org/entity/\")&&!regex(str(?o),\"^http://umbel.org/umbel/\")&&!regex(str(?o),\"^http://dbpedia.org/class/yago/\"))}";
			AGQuery sparql = AGQueryFactory.create(queryString);
			QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
			try {
				ResultSet results = qe.execSelect();
				while(results.hasNext())
				{
					QuerySolution result = results.next();
					RDFNode pref2TBOX = result.get("o");
					if(!pref2TBOX.toString().equals("http://semantic.ege.edu.tr/Ontology/facebookgraphapi#Page"))
					{
						//If it is not page type it can rerun again
						if(pref2TBOX.toString().equals(pref1String)||checkPreferencesConnection(pref1String, pref2TBOX.toString()))
								{
									//If one path is true, return true
									return true;
								}
					}
				}

			}catch(Exception e)
			{
				System.out.println(e.toString());
			}
			
		}else {
			//pref1String is an ABOX
			//pref1String is a TBOX
			String pageQueryString2 = "ASK { <"+pref2String+"> rdf:type owl:Class}";
			AGQuery askSparql2 = AGQueryFactory.create(pageQueryString2);
			QueryExecution pageQE2 = AGQueryExecutionFactory.create(askSparql2, model);
			if(pageQE2.execAsk())
			{
				//pref2String is TBOX, pref2String is ABOX
				//Check TBOX for each superclass of pref1String
				String queryString = "SELECT ?o WHERE {<"+ pref1String +"> rdf:type|rdfs:subClassOf ?o.  FILTER(!regex(str(?o),\"^http://www.wikidata.org/entity/\")&&!regex(str(?o),\"^http://umbel.org/umbel/\")&&!regex(str(?o),\"^http://dbpedia.org/class/yago/\"))}";
				AGQuery sparql = AGQueryFactory.create(queryString);
				QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
				try {
					ResultSet results = qe.execSelect();
					while(results.hasNext())
					{
						QuerySolution result = results.next();
						RDFNode pref1TBOX = result.get("o");
						if(!pref1TBOX.toString().equals("http://semantic.ege.edu.tr/Ontology/facebookgraphapi#Page"))
						{
							//If it is not page type it can rerun again
							if(pref1TBOX.toString().equals(pref2String)||checkPreferencesConnection(pref2String, pref1TBOX.toString()))
									{
										//If one path is true, return true
										return true;
									}
						}
					}
	
				}catch(Exception e)
				{
					System.out.println(e.toString());
				}
			}else {
				//They are both ABOX
				//Check TBOX for each superclass of pref1String
				String queryString = "SELECT ?o WHERE {<"+ pref1String +"> rdf:type|rdfs:subClassOf ?o.  FILTER(!regex(str(?o),\"^http://www.wikidata.org/entity/\")&&!regex(str(?o),\"^http://umbel.org/umbel/\")&&!regex(str(?o),\"^http://dbpedia.org/class/yago/\"))}";
				AGQuery sparql = AGQueryFactory.create(queryString);
				QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
				try {
					ResultSet results = qe.execSelect();
					while(results.hasNext())
					{
						QuerySolution result = results.next();
						RDFNode pref1TBOX = result.get("o");
						if(!pref1TBOX.toString().equals("http://semantic.ege.edu.tr/Ontology/facebookgraphapi#Page"))
						{
							//Check TBOX for each superclass of pref1String
							String queryString2 = "SELECT ?o WHERE {<"+ pref2String +"> rdf:type|rdfs:subClassOf ?o.  FILTER(!regex(str(?o),\"^http://www.wikidata.org/entity/\")&&!regex(str(?o),\"^http://umbel.org/umbel/\")&&!regex(str(?o),\"^http://dbpedia.org/class/yago/\"))}";
							AGQuery sparql2 = AGQueryFactory.create(queryString2);
							QueryExecution qe2 = AGQueryExecutionFactory.create(sparql2, model);
							try {
								ResultSet results2 = qe2.execSelect();
								while(results2.hasNext())
								{
									QuerySolution result2 = results2.next();
									RDFNode pref2TBOX = result2.get("o");
									if(!pref1TBOX.toString().equals("http://semantic.ege.edu.tr/Ontology/facebookgraphapi#Page"))
									{
										//If it is not page type it can rerun again
										if(pref2TBOX.toString().equals(pref1TBOX.toString())||checkPreferencesConnection(pref2TBOX.toString(), pref1TBOX.toString()))
										{
													//If one path is true, return true
													return true;
										}
									}
								}
				
							}catch(Exception e)
							{
								System.out.println(e.toString());
							}
						}
					}
	
				}catch(Exception e)
				{
					System.out.println(e.toString());
				}
			}
			
		}
		return false;
	}
	public void correctPathError() {
		String queryString = "SELECT   DISTINCT ?o { ?s foaf:topic_interest ?o .\n" + 
				"                FILTER(regex(str(?o),\"^http://semantic.ege.edu.tr/Ontology/socialike.owl/\"))}";
		AGQuery sparql = AGQueryFactory.create(queryString);
		QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
		try {
			com.hp.hpl.jena.query.ResultSet results = qe.execSelect();
			while (results.hasNext()) {
				QuerySolution result = results.next();
				RDFNode s = result.get("o");
				//System.out.println(s.toString()+" is starting to removed from model");
				String queryStringRemove = "SELECT   ?s ?p { ?s ?p \""+s.toString()+"\".}";
				s.toString().replace("\"", "");
				RDFNode original = model.getResource(s.toString());
				AGQuery sparqlRemove = AGQueryFactory.create(queryStringRemove);
				QueryExecution qeRemove = AGQueryExecutionFactory.create(sparqlRemove, model);
				try {
					com.hp.hpl.jena.query.ResultSet resultsRemove = qeRemove.execSelect();
					while (resultsRemove.hasNext()) {
							QuerySolution resultNext = resultsRemove.next();
							model.add((Resource)resultNext.get("s"),model.getProperty(resultNext.getResource("p").toString()),original);
							//model.remove((Resource)s,(Property) resultNext.get("p"),resultNext.get(a.toString()));
					}
				}finally {
					qeRemove.close();
				}
			}
		} finally {
			qe.close();
		}
	}
	public void checkAllPreferencesConnection() {
		int preferenceCount = 0;
		int connectionCount = 0;
		String queryString = " SELECT DISTINCT ?p WHERE {\n" + 
				"      ?person foaf:topic_interest ?p. \n" + 
				"      }\n" + 
				"      GROUP BY ?p \n" + 
				"      HAVING (COUNT(?person)>20)";
		AGQuery sparql = AGQueryFactory.create(queryString);
		QueryExecution qe = AGQueryExecutionFactory.create(sparql, model);
		try {
			com.hp.hpl.jena.query.ResultSet results = qe.execSelect();
			while (results.hasNext()) {
				QuerySolution result = results.next();
				RDFNode s1 = result.get("p");
				preferenceCount++;
				AGQuery sparql2 = AGQueryFactory.create(queryString);
				QueryExecution qe2 = AGQueryExecutionFactory.create(sparql2, model);
				try {
					com.hp.hpl.jena.query.ResultSet results2 = qe2.execSelect();
					while (results2.hasNext()) {
						QuerySolution result2 = results2.next();
						RDFNode s2 = result2.get("p");
						if(!s1.equals(s2))
						{
							try {
								if(checkPreferencesConnectionWithTBOXCheck(s1.toString(), s2.toString()))
								{
									connectionCount++;
									System.out.println("Connection Count = "+connectionCount+" for preference duos "+preferenceCount*preferenceCount );
								}
							} catch (ParseException e) {
								//e.printStackTrace();
							}
						}
					}
				} finally {
					qe.close();
				}
			}
			System.out.println("Connection/Preference = "+connectionCount+","+preferenceCount);
		} finally {
			qe.close();
		}
	}
	public void purgeSimilarityValuesMoreThanOne() {
		double preferenceSimilarity1=0.0;
		//Property subject = model.getProperty(SIM_NS+"subject");
		//Property object = model.getProperty(SIM_NS+"object");
		Property weight = model.getProperty(SIM_NS+"weight");
		Property method = model.getProperty(SIM_NS+"method");
		//Resource associationClass = model.getResource(SIM_NS+"Association");
		Resource preferenceSimilarityMethod = model.getResource(SIM_NS+"PreferenceSimilarity");
		Resource cosinusSimilarityMethod = model.getResource(SIM_NS+"CosinusSimilarity");
		Resource metaPreferenceSimilarityMethod = model.getResource(SIM_NS+"MetaPreferenceSimilarity");
		String cosinusSimQueryString = "PREFIX sim:<http://purl.org/ontology/similarity/>"
				+ "SELECT ?simValue ?sim ?simMethod WHERE { \n" + 
				"			?simMethod sim:method ?sim." +
				"			?sim sim:weight ?simValue."
				+ "FILTER(?simValue > 1)" + 
				"}" ;
		AGQuery cosinusSimSparql = AGQueryFactory.create(cosinusSimQueryString);
		QueryExecution cosinusSimQE = AGQueryExecutionFactory.create(cosinusSimSparql, model);
		ResultSet simValueResult = cosinusSimQE.execSelect();
		while(simValueResult.hasNext())
		{
			QuerySolution resultSim = simValueResult.next();
			String onePreferenceSimilarityString = resultSim.get("simValue").toString();
			onePreferenceSimilarityString = onePreferenceSimilarityString.substring(0, onePreferenceSimilarityString.length()-41);
			preferenceSimilarity1 = Double.parseDouble(onePreferenceSimilarityString);
			if(preferenceSimilarity1 > 1)
			{
				//Creation of similarity constructs for similarity representation
				Resource similarity1Preference = (Resource) resultSim.get("simMethod");
				
				Resource similarityPreference1Ind = (Resource) resultSim.get("sim");;
				model.remove(similarityPreference1Ind, RDF.type, cosinusSimilarityMethod);
				model.remove(similarityPreference1Ind, RDF.type, preferenceSimilarityMethod);
				model.remove(similarityPreference1Ind, RDF.type, metaPreferenceSimilarityMethod);
				model.remove(similarity1Preference,method,similarityPreference1Ind);
				model.remove(similarityPreference1Ind,weight,model.createTypedLiteral(new Double(preferenceSimilarity1)));
			}
		}	
	}	
}
