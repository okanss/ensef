package com.facebook.similarity;

import com.hp.hpl.jena.rdf.model.RDFNode;

public class PersonalSimilarity {
	private Double[] preferenceSimilarity;
	private int ID;
	private String URL;
	private RDFNode me;
	public PersonalSimilarity(RDFNode s) {
		this.ID = getURLbyID(s);
		this.URL = s.toString();
	}
	private int getURLbyID(RDFNode s) {
		String[] a = s.toString().split("/");
		return Integer.parseInt(a[a.length-1]);
	}
	public int getID() {
		return ID;
	}
	public void setID(int iD) {
		ID = iD;
	}
	public RDFNode getMe() {
		return me;
	}
	public void setMe(RDFNode me) {
		this.me = me;
	}
	public String getURL() {
		return URL;
	}
	public void setURL(String uRL) {
		URL = uRL;
	}
	//This method calculates how similar two nodes are based on their preference, categories and relations.
	public double getPreferenceSimilarity(RDFNode s2)
	{
		if(s2.toString() == this.toString())
			return 1.0;
		else
			if(getSuper(s2).toString().equals(getSuper(this.me).toString()))
				preferenceSimilarity[getURLbyID(s2)] = 0.25;
		return 0.0;
	}
	private RDFNode getSuper(RDFNode child) {
		//GET THE SUPER CLASSES OF CHILD
		return null;
	}
	public double getProfileSimilarity(RDFNode s2)
	{
		return 0.0;
	}
	public double getSocialSimilarity(RDFNode s2)
	{
		return 0.0;
	}
	public void setProfileSimilarity(double profileSimilarity, RDFNode otherPerson)
	{
		
	}

}
