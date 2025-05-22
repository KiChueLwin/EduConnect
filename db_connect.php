<?php
// db_connect.php
// Ensure these match your database configuration
$servername = "localhost"; // Your database host (e.g., 127.0.0.1)
$username = "root"; // Your database user
$password = "Ki291203@@1"; // Your database password (often empty for root on localhost XAMPP)
$dbname = "communicationbook"; // Your database name

// Create connection
$conn = new mysqli($servername, $username, $password, $dbname);

// Check connection
if ($conn->connect_error) {
    // Log the error for server-side debugging (check XAMPP/Apache error logs)
    error_log("Database Connection failed: " . $conn->connect_error);
    // Return a JSON error to the client (Android app) and terminate script execution
    header('Content-Type: application/json');
    die(json_encode(["success" => false, "message" => "Database connection error on server."]));
}

// Set header to return JSON for all API responses.
// This ensures the client knows to expect JSON.
header('Content-Type: application/json');
?>