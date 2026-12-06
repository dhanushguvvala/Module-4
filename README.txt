Java + MySQL Banking System (JDBC)

1. Install MySQL and JDK 17+.
2. Run sql/schema.sql in MySQL.
3. Download MySQL Connector/J (platform independent .jar) and put it in lib/.
4. Edit db.properties with your MySQL username and password.
5. Compile:  javac -cp "lib/*" -d out src/*.java
6. Run (Windows):  java -cp "out;lib/*" Main
   Run (Mac/Linux): java -cp "out:lib/*" Main
