package com.facebook.similarity;

public class SimilarityPair {
	public SimilarityPair(String _person1, String _person2, double _similarityValue) {
		this.setSimilarityValue(_similarityValue);
		this.setPerson1(_person1);
		this.setPerson2(_person2);
	}
	public SimilarityPair() {
	}
	public double getSimilarityValue() {
		return similarityValue;
	}
	public void setSimilarityValue(double similarityValue) {
		this.similarityValue = similarityValue;
	}
	public String getPerson1() {
		return person1;
	}
	public void setPerson1(String _person1) {
		this.person1 = _person1;
	}
	public String getPerson2() {
		return person2;
	}
	public void setPerson2(String person2) {
		this.person2 = person2;
	}
	private double similarityValue = 0.0;
	private String person1 ;
	private String person2 ;

}
