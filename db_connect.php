<?php

$servername = "localhost"; 
$username = "root"; 
$password = ""; 
$dbname = "communicationbook"; 

$base_url = "http://10.0.2.2:8080/CommunicationBookAPI/";

// Create connection
$conn = new mysqli($servername, $username, $password, $dbname);

// Check connection
if ($conn->connect_error) {
    
    error_log("Database Connection failed: " . $conn->connect_error);
    // Return a JSON error to the client 
    header('Content-Type: application/json');
    die(json_encode(["success" => false, "message" => "Database connection error on server."]));
}


header('Content-Type: application/json');
?>