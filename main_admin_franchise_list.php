<?php
header('Content-Type: application/json'); 


include 'db_connect.php';

$conn = new mysqli($servername, $username, $password, $dbname);

if ($conn->connect_error) {
    http_response_code(500); 
    echo json_encode([
        'status' => 'error',
        'message' => 'Database connection failed: ' . $conn->connect_error,
        'franchises' => null
    ]);
    exit();
}


$schId = $_GET['schId'] ?? null; 

if ($schId === null) {
    http_response_code(400); 
    echo json_encode([
        'status' => 'error',
        'message' => 'School ID (schId) is required.',
        'franchises' => null
    ]);
    $conn->close();
    exit();
}

// Prepare SQL query to prevent SQL injection
$sql = "SELECT frID, frName, frAddress, frPhone, frGmail, frStatus, schID, adminID FROM franchise WHERE schID = ?";
$stmt = $conn->prepare($sql);

if ($stmt === false) {
    http_response_code(500); // Internal Server Error
    echo json_encode([
        'status' => 'error',
        'message' => 'Failed to prepare statement: ' . $conn->error,
        'franchises' => null
    ]);
    $conn->close();
    exit();
}

// Bind the school ID parameter
$stmt->bind_param("s", $schId); 

// Execute the query
$stmt->execute();
$result = $stmt->get_result();

$franchises = [];
if ($result->num_rows > 0) {
    while ($row = $result->fetch_assoc()) {
        $franchises[] = $row;
    }
    echo json_encode([
        'status' => 'success',
        'message' => 'Franchises retrieved successfully.',
        'franchises' => $franchises
    ]);
} else {
    // No franchises found for the given school ID
    echo json_encode([
        'status' => 'success', // Still a success, but no data
        'message' => 'No franchises found for the provided school ID.',
        'franchises' => []
    ]);
}

// Close statement and connection
$stmt->close();
$conn->close();

?>