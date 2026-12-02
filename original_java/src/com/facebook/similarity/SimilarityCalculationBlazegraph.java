package com.facebook.similarity;
import static java.lang.System.out;
import gov.nist.msi.ssmpi.similarity.impl.SSTop_WN_Cosine;
import gov.nist.msi.ssmpi.similarity.StringSimilarity;

import java.sql.SQLException;
import java.util.ArrayList;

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
import com.hp.hpl.jena.rdf.model.RDFNode;
import com.hp.hpl.jena.rdf.model.Resource;
import com.hp.hpl.jena.rdf.model.Statement;
import com.hp.hpl.jena.rdf.model.StmtIterator;

public class SimilarityCalculationBlazegraph {
	static FillDatabase db;
	private static AGModel model;
	//INFORMATION ABOUT THE ALLEGROGRAPH SERVER
	static private final String SERVER_URL = "REDACTED";
	//static private final String SERVER_URL = "REDACTED";
	static private final String CATALOG_ID = "/";
	static private final String REPOSITORY_ID = "DAKICK";
	static private final String USERNAME = "REDACTED";
	static private final String PASSWORD = "REDACTED";
	//static private final String TEMPORARY_DIRECTORY = "";
	//NAMESPACE FOR SPARQL QUERIES
	static private ArrayList<SimilarityPair> similarityValues = new ArrayList<SimilarityPair>();
	static private String MY_FOAF_NS = "http://semantic.ege.edu.tr/Ontology/foaf_proje.owl/";
	static final String FOAF_NS = "http://xmlns.com/foaf/0.1/";
	static StringSimilarity stringSim;
	static java.sql.Statement st= null;
	static private Resource centralPointOfNetwork;
	private Resource centralPointOfPeopleNetwork;
	public SimilarityCalculationBlazegraph() throws Exception, SQLException
	{
		db = new FillDatabase();
		model = ConnectAGraph();
		centralPointOfNetwork = getCentralPointwithMostPreference();
		centralPointOfPeopleNetwork = getCentralPointOfKnowsNetwork();
		System.out.println(" Model was created with connection to "+SERVER_URL);
	}
	private Resource getCentralPointOfKnowsNetwork() {
		Resource r = null;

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
			while (results.hasNext()) {
				r = results.next().getResource("referencedPerson");break;
			}
		}catch(Exception e)
		{
			System.out.println(e.toString());
		}
		return r;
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
	public SimilarityMatrix calculateSimilarity() throws ClassNotFoundException, SQLException
	{
		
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
	private double[] getCosinusSimilarity(RDFNode s1Parent, RDFNode s2Parent) {
			float vectorMulti = 0;
			double firstPersonVector = 0, secondPersonVector = 0;
			double sim[] = new double[2] ;
			sim[0] = sim[1] = 0.0;
			Resource s1ParentResource = model.getResource(s1Parent.toString());
			Resource s2ParentResource = model.getResource(s2Parent.toString());
			//Get all properties of two resource
			StmtIterator s1ParentProperties = model.listStatements(s1ParentResource, null, (RDFNode) null);
			StmtIterator s2ParentProperties = model.listStatements(s2ParentResource, null, (RDFNode) null);
			//Get the property based central point?
			//Resource centralPoint = getCentralPointwithMostPreference();
			Resource centralPoint = centralPointOfNetwork;
			if(centralPoint == null)
			{
				System.out.println("There is no central point");
			}else{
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
							//square of any preference matched
							s = s*s;
							//Sum up all squares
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
								//square of any preference matched
								s = s*s;
								//Sum up all squares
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
							//square of any preference matched
							s = s*s;
							//Sum up all squares
							vectorMulti = vectorMulti +s;
						}
					}
				}
				if(firstPersonVector != 0.0 && secondPersonVector != 0.0)
					sim[0] = sim[1] = vectorMulti/(Math.sqrt(firstPersonVector)*Math.sqrt(secondPersonVector));
				//sim[0] = (matchedProperty * 0.2 + matchedValue*0.8)/numberOfProperty1;
				//sim[1] = (matchedProperty * 0.2 + matchedValue*0.8)/numberOfProperty2;
			return sim;
		}
			sim[0] = sim[1] = -1.0;
			return sim;

	}
	/*******************************************************************
	 * 
	 * This method is used for getting central point of the network. It is
	 * based on the person with the most preference. 
	 */
	private Resource getCentralPointwithMostPreference() {
		Resource r = null;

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
	/*******************************************************************
	 * 
	 * This method is used for getting central point of the network. It is
	 * based on the most known person with the same property.
	 */
	@SuppressWarnings("unused")
	private Resource getCentralPointwithProperty(RDFNode property) {
		Resource r = null;
		
		property.toString();
		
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
							onePreferenceSimilarity += (preferenceSimilarity * 0.7 + parentSimilarity * 0.3);	
							out.println("Similarity between "+o1.toString()+" and "+o2.toString()+" is "+onePreferenceSimilarity+"with preference similarity as "+preferenceSimilarity+" and parent similarity as "+parentSimilarity+" with preference count is "+prefCount2+" for preference "+prefCount);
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
	//This is the test method for similarity calculation for two inputs
		public void testSimilaritySaveOption(String firstPerson, String secondPerson) {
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
									//This is where parentSimilarity is calculated.
									parentSimilarity = prefParentSimilarity/parentMatchCount;	
								}
								//This is where preference similarity based on preference cosinus and parent similarity values.
								double otherPreferenceSimilarity = (preferenceSimilarity * 0.7 + parentSimilarity * 0.3);
								onePreferenceSimilarity += (preferenceSimilarity * 0.7 + parentSimilarity * 0.3);	
								//out.println("Similarity between "+o1.toString()+" and "+o2.toString()+" is "+onePreferenceSimilarity+"with preference similarity as "+preferenceSimilarity+" and parent similarity as "+parentSimilarity+" with preference count is "+prefCount2+" for preference "+prefCount);
								try{
									java.sql.Statement st5 = db.getCon().createStatement();
									st5.executeUpdate("INSERT INTO preferencesimilarityvalues (preference1URI, preference2URI, similarityValue) VALUES ('"+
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
				selfSimilarity /= prefCount; 
			//Preference based similarity value is added.
			SimilarityPair simP1 = new SimilarityPair(firstPerson,secondPerson,selfSimilarity);
			similarityValues.add(simP1);
			//st.executeUpdate("INSERT INTO preference_similarity (uid1,uid2, simValue) VALUES ('"+
				//	simP1.getPerson1()+"','"+simP1.getPerson2()+"',"+simP1.getSimilarityValue()+")");
			//out.println("1 row affected");
			//System.out.println("<" + firstPerson +"> and <"+secondPerson+"> are "+simP1.getSimilarityValue()+" similar.");
			return selfSimilarity;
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
}
