<?php

ini_set('display_errors', 1); // For debugging: display errors. Set to 0 for production.
ini_set('display_startup_errors', 1); // For debugging: display startup errors. Set to 0 for production.
error_reporting(E_ALL);

header("Content-Type: application/json");

// Include your database connection file
include 'db_connect.php'; 

$response = array();

// Function to generate the next sequential 'all_categories_post' ID (e.g., ACP000001)
function generateNextAcpID($conn) {
    $last_id_num = 0; 
    // Query to find the highest existing numeric part of acpID
    $sql_last_id = "SELECT acpID FROM all_categories_post 
                    WHERE acpID LIKE 'ACP%' 
                    AND LENGTH(acpID) = 9 
                    AND SUBSTRING(acpID, 4) REGEXP '^[0-9]{6}$' -- Ensures the numeric part is 6 digits
                    ORDER BY CAST(SUBSTRING(acpID, 4) AS UNSIGNED) DESC 
                    LIMIT 1";
    
    $result_last_id = $conn->query($sql_last_id);

    if ($result_last_id && $result_last_id->num_rows > 0) {
        $row = $result_last_id->fetch_assoc();
        // Extract the numeric part and increment
        if (preg_match('/^ACP(\d{6})$/', $row['acpID'], $matches)) {
            $last_id_num = (int) $matches[1];
        }
    }
    // Format the new ID with leading zeros
    return "ACP" . str_pad($last_id_num + 1, 6, '0', STR_PAD_LEFT);
}

// Check for POST request method
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    // Read raw JSON input from the request body
    $json_data = file_get_contents("php://input");
    
    // --- NEW DEBUGGING LOGS ---
    error_log("create_all_categories_post.php: Raw POST input: " . ($json_data ?: "EMPTY_INPUT"));
    // --- END NEW DEBUGGING LOGS ---

    $data = json_decode($json_data, true); 
    
    // --- NEW DEBUGGING LOGS ---
    if (json_last_error() !== JSON_ERROR_NONE) {
        error_log("create_all_categories_post.php: JSON decode error: " . json_last_error_msg());
    } else {
        error_log("create_all_categories_post.php: Decoded JSON data: " . print_r($data, true));
    }
    // --- END NEW DEBUGGING LOGS ---

    // Check if JSON decoding was successful and data is not empty
    if (json_last_error() === JSON_ERROR_NONE && !empty($data)) {
        
        // Extract required parameters for the main post
        $trID = $data['trID'] ?? '';
        $catID = $data['catID'] ?? ''; // This is the ID from the 'category' table
        $schID = $data['schID'] ?? ''; // School ID, as confirmed to be in all_categories_post
        $acpTitle = $data['postTitle'] ?? ''; // Maps from Android's postTitle
        $acpDesc = $data['postDesc'] ?? ''; // Maps from Android's postDesc (summary)
        
        // Extract and decode targeted audience IDs (these are expected as JSON arrays)
        $targetedFranchisesJson = $data['targetedFranchises'] ?? '[]';
        $targetedProgramsJson = $data['targetedPrograms'] ?? '[]';
        $targetedClassesJson = $data['targetedClasses'] ?? '[]';

        $targetedFranchises = json_decode($targetedFranchisesJson, true);
        $targetedPrograms = json_decode($targetedProgramsJson, true);
        $targetedClasses = json_decode($targetedClassesJson, true);

        // Determine the single target_frID, target_pgID, target_clID
        $target_frID = !empty($targetedFranchises) ? $targetedFranchises[0] : NULL;
        $target_pgID = !empty($targetedPrograms) ? $targetedPrograms[0] : NULL;
        $target_clID = !empty($targetedClasses) ? $targetedClasses[0] : NULL;
        
        // --- Debugging Logs (Remove in Production) ---
        error_log("create_all_categories_post.php: Received trID: $trID, catID: $catID, schID: $schID, acpTitle: $acpTitle, acpDesc: $acpDesc");
        error_log("create_all_categories_post.php: Decoded target_frID: " . ($target_frID ?? 'NULL') . ", target_pgID: " . ($target_pgID ?? 'NULL') . ", target_clID: " . ($target_clID ?? 'NULL'));
        // --- End Debugging Logs ---

        // Basic validation for essential fields
        if (empty($trID) || empty($catID) || empty($acpTitle) || empty($schID)) {
            $response['status'] = "error";
            $response['message'] = "Missing required fields: Teacher ID, Category ID, Post Title, School ID.";
            echo json_encode($response);
            $conn->close();
            exit();
        }

        $conn->begin_transaction(); // Start a database transaction for atomicity

        try {
            // Generate a new unique acpID
            $new_acp_id = generateNextAcpID($conn);

            // CORRECTED INSERT STATEMENT & BIND_PARAM ORDER TO MATCH YOUR TABLE SCHEMA EXACTLY
            // Table order: acpID, trID, catID, schID, acpTitle, acpDesc, target_frID, target_pgID, target_clID
            $stmt_insert_post = $conn->prepare("INSERT INTO all_categories_post (acpID, trID, catID, schID, acpTitle, acpDesc, target_frID, target_pgID, target_clID) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)");
            
            if ($stmt_insert_post === false) {
                throw new Exception("Failed to prepare main post insert statement: " . $conn->error);
            }

            // Bind parameters in the CORRECT order to match the INSERT statement and table schema
            // 'sssssssss' -> 9 strings
            $stmt_insert_post->bind_param("sssssssss", $new_acp_id, $trID, $catID, $schID, $acpTitle, $acpDesc, $target_frID, $target_pgID, $target_clID);
            
            if (!$stmt_insert_post->execute()) {
                if ($conn->errno == 1062) { 
                    throw new Exception("Duplicate post ID generated. Please try again.");
                } else {
                    throw new Exception("Failed to insert main post record: " . $stmt_insert_post->error);
                }
            }
            $stmt_insert_post->close();
            
            $conn->commit(); // Commit the transaction

            $response['status'] = "success";
            $response['message'] = "Post created successfully!";
            $response['postID'] = $new_acp_id; // Return the new acpID

        } catch (Exception $e) {
            $conn->rollback(); // Rollback transaction on error
            error_log("create_all_categories_post.php error: " . $e->getMessage());
            $response['status'] = "error";
            $response['message'] = $e->getMessage();
        }

    } else {
        $response['status'] = "error";
        $response['message'] = "Invalid JSON input or empty data. " . json_last_error_msg();
    }
} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST requests are allowed.";
}

echo json_encode($response);
$conn->close();

?>
