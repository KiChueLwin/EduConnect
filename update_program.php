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

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $data = json_decode(file_get_contents("php://input"), true);

    $pgID = $data['pgID'] ?? '';
    $pgName = $data['pgName'] ?? '';
    $pgStatus = $data['pgStatus'] ?? 'Active'; 
    $selectedFranchiseIDs = $data['selectedFranchiseIDs'] ?? []; // Array of franchise IDs

    if (empty($pgID) || empty($pgName)) {
        $response['status'] = "error";
        $response['message'] = "Program ID and Program Name are required for update.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Start a transaction for atomicity
    $conn->begin_transaction();

    try {
        // Step 1: Update program details
        $update_program_stmt = $conn->prepare("UPDATE program SET pgName = ?, pgStatus = ? WHERE pgID = ?");
        if ($update_program_stmt === false) {
            throw new Exception("Failed to prepare program update statement: " . $conn->error);
        }
        $update_program_stmt->bind_param("sss", $pgName, $pgStatus, $pgID);
        $update_program_stmt->execute();
        $update_program_stmt->close();

        // Step 2: Delete existing frapro entries for this pgID
        $delete_frapro_stmt = $conn->prepare("DELETE FROM frapro WHERE pgID = ?");
        if ($delete_frapro_stmt === false) {
            throw new Exception("Failed to prepare frapro delete statement: " . $conn->error);
        }
        $delete_frapro_stmt->bind_param("s", $pgID);
        $delete_frapro_stmt->execute();
        $delete_frapro_stmt->close();

        // Step 3: Insert new frapro entries
        if (!empty($selectedFranchiseIDs)) {
            $insert_frapro_sql = "INSERT INTO frapro (frID, pgID) VALUES (?, ?)";
            $insert_frapro_stmt = $conn->prepare($insert_frapro_sql);
            if ($insert_frapro_stmt === false) {
                throw new Exception("Failed to prepare frapro insert statement: " . $conn->error);
            }

            foreach ($selectedFranchiseIDs as $frID) {
                $insert_frapro_stmt->bind_param("ss", $frID, $pgID);
                $insert_frapro_stmt->execute();
            }
            $insert_frapro_stmt->close();
        }

        // If all steps are successful, commit the transaction
        $conn->commit();
        $response['status'] = "success";
        $response['message'] = "Program updated successfully.";

    } catch (Exception $e) {
        // If any error occurs, rollback the transaction
        $conn->rollback();
        $response['status'] = "error";
        $response['message'] = "Failed to update program: " . $e->getMessage();
        error_log("Update Program Error: " . $e->getMessage()); // Log error on server
    } finally {
        $conn->close();
    }

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST requests are allowed.";
    echo json_encode($response);
    $conn->close();
}

echo json_encode($response);
?>