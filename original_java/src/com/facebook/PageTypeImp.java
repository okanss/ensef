package com.facebook;

public class PageTypeImp implements PageType {

	private String typeName;
	
	public String getTypeName() {
		return typeName;
	}

	public void setTypeName(String typeName) {
		this.typeName = typeName;
	}

	@Override
	public PageType getInfo() {
		
		/* This method is to get the information about the type of each Page. It retrieve the 
		information from DaKick, DBpedia and Linked Data information sources.
		*/
		
		return null;
	}

}
