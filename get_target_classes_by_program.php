<?php

ini_set('display_errors', 1); // For debugging: display errors. Set to 0 for production.
ini_set('display_startup_errors', 1); // For debugging: display startup errors. Set to 0 for production.
error_reporting(E_ALL);

header("Content-Type: application/json");

include 'db_connect.php'; // Your database connection details

$response = array();

if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    // CORRECTED: Use 'progID' as the parameter name, to match Kotlin's ApiService @Query("progID")
    $progID = $_GET['progID'] ?? ''; // Now looking for 'progID' in the URL query string

    if (empty($progID)) {
        $response['status'] = "error";
        $response['message'] = "Program ID (progID) is required to fetch classes."; // Message updated
        echo json_encode($response);
        $conn->close(); // Close connection before exiting
        exit();
    }

    $classes = array();

    // SQL QUERY uses 'pgID' (column name in your 'class' table)
    $sql = "SELECT clID, clName FROM class WHERE pgID = ? AND clStatus = 'Active' ORDER BY clName ASC"; 
    $stmt = $conn->prepare($sql);

    if ($stmt === false) {
        error_log("get_target_classes_by_program.php: Failed to prepare statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare query.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Bind the parameter (s = string)
    $stmt->bind_param("s", $progID); // Bind $progID to the query
    $stmt->execute();
    $result = $stmt->get_result();

    if ($result) {
        if ($result->num_rows > 0) {
            while ($row = $result->fetch_assoc()) {
                $classes[] = [
                    'classID' => $row['clID'],
                    'className' => $row['clName'],
                    'progID' => $progID // Include the program ID for client-side reference
                ];
            }
            $response['status'] = "success";
            $response['message'] = "Classes fetched successfully for program ID: $progID."; // Message updated
            $response['classes'] = $classes;
        } else {
            $response['status'] = "success";
            $response['message'] = "No active classes found for the given program ID: $progID."; // Message updated
            $response['classes'] = [];
        }
        $result->free();
    } else {
        error_log("get_target_classes_by_program.php: Query execution failed: " . $stmt->error);
        $response['status'] = "error";
        $response['message'] = "Failed to fetch classes.";
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response);
$conn->close();
?>
