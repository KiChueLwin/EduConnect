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
    $pgID = $_GET['pgID'] ?? '';

    if (empty($pgID)) {
        $response['status'] = "error";
        $response['message'] = "Program ID (pgID) is required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Fetch program details
    $program_details_stmt = $conn->prepare("SELECT pgID, pgName, pgStatus, created_at FROM program WHERE pgID = ?");
    if ($program_details_stmt === false) {
        $response['status'] = "error";
        $response['message'] = "Failed to prepare program details statement: " . $conn->error;
        echo json_encode($response);
        $conn->close();
        exit();
    }
    $program_details_stmt->bind_param("s", $pgID);
    $program_details_stmt->execute();
    $program_result = $program_details_stmt->get_result();

    if ($program_result->num_rows === 0) {
        $response['status'] = "error";
        $response['message'] = "Program not found.";
        echo json_encode($response);
        $program_details_stmt->close();
        $conn->close();
        exit();
    }

    $program_data = $program_result->fetch_assoc();
    $program_details_stmt->close();

    // Fetch associated franchise IDs and names
    $associated_franchises_stmt = $conn->prepare("
        SELECT f.frID, f.frName
        FROM frapro fp
        INNER JOIN franchise f ON fp.frID = f.frID
        WHERE fp.pgID = ?
    ");
    if ($associated_franchises_stmt === false) {
        $response['status'] = "error";
        $response['message'] = "Failed to prepare associated franchises statement: " . $conn->error;
        echo json_encode($response);
        $conn->close();
        exit();
    }
    $associated_franchises_stmt->bind_param("s", $pgID);
    $associated_franchises_stmt->execute();
    $associated_franchises_result = $associated_franchises_stmt->get_result();

    $selected_franchises = array();
    if ($associated_franchises_result->num_rows > 0) {
        while ($row = $associated_franchises_result->fetch_assoc()) {
            $selected_franchises[] = $row;
        }
    }
    $associated_franchises_stmt->close();

    $response['status'] = "success";
    $response['message'] = "Program details retrieved successfully.";
    $response['program'] = $program_data;
    $response['selected_franchises'] = $selected_franchises; // Array of {frID, frName} objects

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET requests are allowed.";
}

echo json_encode($response);
$conn->close();
?>