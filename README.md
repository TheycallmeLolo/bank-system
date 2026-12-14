# Bank Account System

A console banking application in Java, connected to Microsoft SQL Server through JDBC. I built it to practise OOP, JDBC and database transactions.

## Features

- Login with a password, with 3 attempts
- Deposit, withdraw and transfer between accounts
- Every operation is saved, and each account shows its last 10 operations
- Transfers run inside one database transaction: commit on success, rollback on any error, so money never disappears from one side only

## Tech

- Java (OOP, exceptions, collections)
- JDBC with PreparedStatement
- Microsoft SQL Server

## Project structure

- Main.java - menus and user input
- BankDAO.java - all the SQL: queries and updates
- DatabaseConnection.java - opens the database connection

## Database

CREATE TABLE users (
    userId   INT PRIMARY KEY IDENTITY,
    name     NVARCHAR(100),
    password NVARCHAR(100),
    balance  DECIMAL(18,2)
);

CREATE TABLE history (
    id        INT PRIMARY KEY IDENTITY,
    userId    INT,
    operation NVARCHAR(50),
    amount    DECIMAL(18,2),
    createdAt DATETIME DEFAULT GETDATE()
);
Adjust the column names to match the code.

## How to run

1. Create the database and the tables above in SQL Server.
2. Set the connection values as environment variables, never inside the code:
   - DB_URL, for example jdbc:sqlserver://localhost:1433;databaseName=BankDB
   - DB_USER
   - DB_PASSWORD
3. Run Main.java.

## What I learned

- Why PreparedStatement instead of building SQL strings by hand (SQL injection)
- Why a transfer has to be a single transaction: setAutoCommit(false), commit, rollback
- Checking what executeUpdate() returns to know whether the row actually changed