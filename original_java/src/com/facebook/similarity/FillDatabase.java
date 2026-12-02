package com.facebook.similarity;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public class FillDatabase {
	private Connection con ;
	public FillDatabase() throws ClassNotFoundException, SQLException 
	{
		connectDB();
	}
	public FillDatabase(String databaseName) throws ClassNotFoundException, SQLException 
	{
		connectDB(databaseName);
	}

	private void connectDB() throws ClassNotFoundException, SQLException {
		//Register the JDBC driver for MySQL.
		 Class.forName("com.mysql.jdbc.Driver");

		 //Define URL of database server for
		 // database named mysql on the localhost
		 // with the default port number 3306.
		 String url = "REDACTED";

		 //Get a connection to the database for a
		 // user named root with a blank password.
		 // This user is the default administrator
		 // having full privileges to do anything.
		 setCon(DriverManager.getConnection(url,"REDACTED", "REDACTED"));

		 //Display URL and connection information
		 System.out.println("URL: " + url);
		 System.out.println("Connection: " + getCon());
	}
	private void connectDB(String databaseName) throws ClassNotFoundException, SQLException {
		//Register the JDBC driver for MySQL.
		 Class.forName("com.mysql.jdbc.Driver");

		 //Define URL of database server for
		 // database named mysql on the localhost
		 // with the default port number 3306.
		 String url = "REDACTED"+databaseName;

		 //Get a connection to the database for a
		 // user named root with a blank password.
		 // This user is the default administrator
		 // having full privileges to do anything.
		 setCon(DriverManager.getConnection(url,"REDACTED", "REDACTED"));

		 //Display URL and connection information
		 System.out.println("URL: " + url);
		 System.out.println("Connection: " + getCon());
	}

	public Connection getCon() {
		return con;
	}

	public void setCon(Connection con) {
		this.con = con;
	}
}
