<?php

$servername = "localhost";
$username = "root";
$password = "";
$dbname = "db_communicationbook"; 


$base_url = "http://10.0.2.2:8080/CommunicationBookAPI/";


$conn = new mysqli($servername, $username, $password, $dbname);


if ($conn->connect_error) {
    
    error_log("Database Connection Failed: " . $conn->connect_error);

    
    header('Content-Type: application/json');
    echo json_encode(["status" => "error", "message" => "Database connection error on server."]);
    exit(); 
}


if (!$conn->set_charset("utf8mb4")) {
    error_log("Failed to set charset to utf8mb4: " . $conn->error);
    if (!$conn->set_charset("utf8")) {
        error_log("Failed to set charset to utf8: " . $conn->error);
    }
}


error_log("DB Connection established. Charset: " . $conn->character_set_name() . ", Server Info: " . $conn->server_info);



?>