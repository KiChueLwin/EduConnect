<?php

// For production: set display_errors to 0
ini_set('display_errors', 0);
ini_set('display_startup_errors', 0);
error_reporting(E_ALL);

header("Content-Type: application/json");

include 'db_connect.php'; // Include your database connection details

$response = array();

$conn = new mysqli($servername, $username, $password, $dbname);

if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error);
    $response['status'] = "error";
    $response['message'] = "Database connection failed.";
    echo json_encode($response);
    exit();
}

if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    $schID = $_GET['schID'] ?? '';
    $excludeCatName = $_GET['excludeCatName'] ?? ''; // Category name to exclude

    if (empty($schID)) {
        $response['status'] = "error";
        $response['message'] = "School ID is required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $categories = array();

    $sql = "SELECT catID, catName, catStatus, schID FROM category WHERE schID = ? AND catStatus = 'Active'";
    $params = "s";
    $values = [$schID];

    if (!empty($excludeCatName)) {
        $sql .= " AND catName <> ?"; // Add exclusion condition
        $params .= "s";
        $values[] = $excludeCatName;
    }

    $sql .= " ORDER BY catName ASC"; // Order alphabetically

    $stmt = $conn->prepare($sql);
    if ($stmt === false) {
        error_log("get_categories_excluding_one.php: Failed to prepare statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare query.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Bind parameters dynamically
    $stmt->bind_param($params, ...$values);
    $stmt->execute();
    $result = $stmt->get_result();

    while ($row = $result->fetch_assoc()) {
        $categories[] = $row;
    }

    if (!empty($categories)) {
        $response['status'] = "success";
        $response['message'] = "Categories fetched successfully.";
        $response['categories'] = $categories;
    } else {
        $response['status'] = "error"; // Changed to error if no categories match
        $response['message'] = "No active categories found for this school matching criteria.";
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response);
$conn->close();

?>
