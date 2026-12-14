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
```sql
CREATE TABLE users (
  userId INT PRIMARY KEY IDENTITY(1001, 1),
  userName NVARCHAR(100) NOT NULL,
  password NVARCHAR(255) NOT NULL,
  balance BIGINT NOT NULL DEFAULT 0 CHECK (balance >= 0)
);

CREATE TABLE history (
  historyId INT PRIMARY KEY IDENTITY(1, 1),
  user_id INT NOT NULL,
  status VARCHAR(20) NOT NULL,
  message NVARCHAR(255) NOT NULL,
  createdAt DATETIME NOT NULL DEFAULT GETDATE(),
  CONSTRAINT FK_History_Users FOREIGN KEY (user_id) REFERENCES users(userId) ON DELETE CASCADE
);
```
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
