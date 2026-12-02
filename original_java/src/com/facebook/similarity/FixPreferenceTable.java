package com.facebook.similarity;

import java.sql.SQLException;

public class FixPreferenceTable {
	static FillDatabase db;
	
	public FixPreferenceTable() throws Exception, SQLException
	{
		db = new FillDatabase();
	}
	protected void clearTable() throws SQLException
	{

		java.sql.Statement st2 = db.getCon().createStatement();
		java.sql.ResultSet ResultSet = st2.executeQuery("SELECT * FROM preferencesimilarityvalues_cleaned");
		try {
			if(ResultSet.next())
			{
				 Double simValue = ResultSet.getDouble("similarityValue");
				 String preference1URI = ResultSet.getString("preference1URI");
				 String preference2URI = ResultSet.getString("preference2URI");
				 if(simValue > 1)
				 {
					java.sql.Statement updateStatement = db.getCon().createStatement();
				 	updateStatement.executeUpdate("UPDATE prerencesimilarityvalues_cleaned SET  similarityValue = 1.0 WHERE "
				 			+ "preference1URI = '"+preference1URI+"' "
				 					+ "preference2URI = '"+preference2URI+"'");
				 }
			}
		} catch (SQLException e) {
			System.out.println("Result Set Error");
			e.printStackTrace();
		}
	}

}
