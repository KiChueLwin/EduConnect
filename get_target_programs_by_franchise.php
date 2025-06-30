<?php

ini_set('display_errors', 0);
ini_set('display_startup_errors', 0);
error_reporting(E_ALL);

header("Content-Type: application/json");

include 'db_connect.php'; // Your database connection details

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
    // Corrected: Use 'frID' as the parameter name for franchise ID
    $frID = $_GET['frID'] ?? '';

    if (empty($frID)) {
        $response['status'] = "error";
        $response['message'] = "Franchise ID (frID) is required to fetch programs.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $programs = array();

    // Query: Join 'program' table with 'frapro' table to filter by frID
    // Ensure 'program' table uses 'pgID' and 'pgName', and 'frapro' uses 'pgID' and 'frID'
    $sql = "
        SELECT 
            p.pgID, 
            p.pgName 
        FROM program p
        JOIN frapro fp ON p.pgID = fp.pgID  -- Join through the frapro link table
        WHERE fp.frID = ? AND p.pgStatus = 'Active' -- Filter by frID and ensure program is active
        ORDER BY p.pgName ASC
    ";
    $stmt = $conn->prepare($sql);

    if ($stmt === false) {
        error_log("get_target_programs_by_franchise.php: Failed to prepare statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare query.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("s", $frID);
    $stmt->execute();
    $result = $stmt->get_result();

    if ($result) {
        if ($result->num_rows > 0) {
            while ($row = $result->fetch_assoc()) {
                // Ensure the output keys match what Kotlin expects (progID, progName)
                $programs[] = [
                    'progID' => $row['pgID'], // Map pgID from DB to progID for Android data class
                    'progName' => $row['pgName']
                ];
            }
            $response['status'] = "success";
            $response['message'] = "Programs fetched successfully for franchise ID: $frID.";
            $response['programs'] = $programs;
        } else {
            $response['status'] = "success";
            $response['message'] = "No active programs found for the given franchise ID: $frID.";
            $response['programs'] = [];
        }
        $result->free();
    } else {
        error_log("get_target_programs_by_franchise.php: Query failed: " . $stmt->error);
        $response['status'] = "error";
        $response['message'] = "Failed to fetch programs.";
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response);
$conn->close();

?>
