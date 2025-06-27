<?php

header("Content-Type: application/json");
include 'db_connect.php'; 

$response = array();

$conn = new mysqli($servername, $username, $password, $dbname);

if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error);
    echo json_encode(["status" => "error", "message" => "Database connection failed."]);
    exit();
}

if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    $schID = $_GET['schID'] ?? '';

    if (empty($schID)) {
        $response['status'] = "error";
        $response['message'] = "School ID (schID) is required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // SQL query to fetch classes associated with the given school ID,
    // including the program name for display.
    // REMOVED 'c.created_at AS classCreatedAt' because it's causing an "Unknown column" error.
    $sql = "
        SELECT c.clID, c.clName, c.clStatus,
               p.pgID, p.pgName AS pgName
        FROM class c
        JOIN program p ON c.pgID = p.pgID
        JOIN frapro fp ON p.pgID = fp.pgID
        JOIN franchise f ON fp.frID = f.frID
        WHERE f.schID = ?
        GROUP BY c.clID -- Group by clID to avoid duplicate classes if linked to multiple franchises under same school
        ORDER BY c.clName ASC;
    ";

    $stmt = $conn->prepare($sql);
    if ($stmt === false) {
        $response['status'] = "error";
        $response['message'] = "Failed to prepare statement: " . $conn->error;
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("s", $schID);
    $stmt->execute();
    $result = $stmt->get_result();

    $classes = array();
    if ($result->num_rows > 0) {
        while ($row = $result->fetch_assoc()) {
            $classes[] = $row;
        }
        $response['status'] = "success";
        $response['message'] = "Classes retrieved successfully.";
        $response['classes'] = $classes;
    } else {
        $response['status'] = "success"; // Still success, just 0 classes
        $response['message'] = "No classes found for this school.";
        $response['classes'] = []; // Empty array
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response);
$conn->close();

?>
