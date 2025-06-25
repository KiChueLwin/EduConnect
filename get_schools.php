<?php
header("Content-Type: application/json"); // Indicate that the response is JSON
ini_set('display_errors', 1); // For debugging: display errors
error_reporting(E_ALL); // For debugging: report all errors

include 'db_connect.php';

// Create connection
$conn = new mysqli($servername, $username, $password, $dbname);

// Check connection
if ($conn->connect_error) {
    echo json_encode(["status" => "error", "message" => "Connection failed: " . $conn->connect_error]);
    exit();
}

// --- Receive Search Query ---
// Get the search query from GET request, if any
$searchQuery = $_GET['query'] ?? '';

// --- Build SQL Query ---
// Select schID, schName, and schLogo from your 'school' table
// IMPORTANT: Added WHERE schStatus = 'Active'
$sql = "SELECT schID, schName, schLogo FROM school WHERE schStatus = 'Active'";
$params = [];
$types = "";

if (!empty($searchQuery)) {
    // Add WHERE clause for searching by school ID or name
    // AND operator ensures both active status AND search query are met
    $sql .= " AND (schID LIKE ? OR schName LIKE ?)";
    $searchParam = "%" . $searchQuery . "%";
    $params[] = $searchParam;
    $params[] = $searchParam;
    $types = "ss"; // two strings for search parameters
}

$sql .= " ORDER BY schName ASC"; // Order by school name alphabetically

// Prepare statement
$stmt = $conn->prepare($sql);

if ($stmt === false) {
    echo json_encode(["status" => "error", "message" => "Prepare failed: " . $conn->error]);
    $conn->close();
    exit();
}

// Bind parameters if there's a search query
if (!empty($params)) {
    $stmt->bind_param($types, ...$params);
}

// Execute statement
if (!$stmt->execute()) {
    echo json_encode(["status" => "error", "message" => "Execute failed: " . $stmt->error]);
    $stmt->close();
    $conn->close();
    exit();
}

$result = $stmt->get_result();
$schools = [];

if ($result->num_rows > 0) {
    // Construct the full URL for the logo
    // !!! IMPORTANT: Adjust this base URL to match your server where images are hosted !!!
    $base_logo_url = "http://10.0.2.2:8080/CommunicationBookAPI/"; 

    while ($row = $result->fetch_assoc()) {
        $logo_full_url = null;
        if (!empty($row['schLogo'])) {
            $logo_full_url = $base_logo_url . $row['schLogo'];
        }

        $schools[] = [
            "id" => $row['schID'],
            "name" => $row['schName'],
            "logo_url" => $logo_full_url
        ];
    }
    echo json_encode(["status" => "success", "message" => "Active schools retrieved successfully.", "schools" => $schools]);
} else {
    // No active schools found
    echo json_encode(["status" => "success", "message" => "No active schools found.", "schools" => []]);
}

// --- Close Connections ---
$stmt->close();
$conn->close();

?>