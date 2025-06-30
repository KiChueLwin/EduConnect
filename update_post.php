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

/**
 * Function to safely unquote and trim a string.
 */
function unquoteAndTrimString($str) {
    if (is_string($str)) {
        // Only remove quotes if present at start and end
        if (strlen($str) >= 2 && $str[0] == '"' && $str[strlen($str) - 1] == '"') {
            $str = substr($str, 1, -1);
        }
        return trim($str);
    }
    return $str;
}

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    // Android is sending data as form-data, so use $_POST
    $postID = unquoteAndTrimString($_POST['postID'] ?? '');
    $postTitle = unquoteAndTrimString($_POST['postTitle'] ?? '');
    $postDesc = unquoteAndTrimString($_POST['postDesc'] ?? '');
    $catID = unquoteAndTrimString($_POST['catID'] ?? '');

    // These new fields are for all_categories_post and come as JSON strings
    $targetedFranchisesJson = unquoteAndTrimString($_POST['targetedFranchises'] ?? '[]');
    $targetedProgramsJson = unquoteAndTrimString($_POST['targetedPrograms'] ?? '[]');
    $targetedClassesJson = unquoteAndTrimString($_POST['targetedClasses'] ?? '[]');

    error_log("update_post.php: Received data - postID: $postID, postTitle: $postTitle, catID: $catID");
    error_log("update_post.php: Targeted JSONs - Franchises: $targetedFranchisesJson, Programs: $targetedProgramsJson, Classes: $targetedClassesJson");


    // Decode JSON strings into PHP arrays
    $targetedFranchises = json_decode($targetedFranchisesJson, true);
    $targetedPrograms = json_decode($targetedProgramsJson, true);
    $targetedClasses = json_decode($targetedClassesJson, true);

    // Determine the single target_frID, target_pgID, target_clID for all_categories_post
    $target_frID = !empty($targetedFranchises) ? $targetedFranchises[0] : NULL;
    $target_pgID = !empty($targetedPrograms) ? $targetedPrograms[0] : NULL;
    $target_clID = !empty($targetedClasses) ? $targetedClasses[0] : NULL;

    error_log("update_post.php: Decoded targets - target_frID: " . ($target_frID ?? 'NULL') . ", target_pgID: " . ($target_pgID ?? 'NULL') . ", target_clID: " . ($target_clID ?? 'NULL'));


    if (empty($postID) || empty($postTitle) || empty($postDesc) || empty($catID)) {
        $response['status'] = "error";
        $response['message'] = "All fields (postID, postTitle, postDesc, catID) are required.";
        error_log("update_post.php: Validation failed - Missing required fields.");
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $affectedRows = 0;
    $tableToUpdate = '';
    $idColumn = '';
    $titleColumn = '';
    $descColumn = '';
    $catIdColumn = '';
    $sql = '';
    $bind_types = '';
    $bind_params = [];

    // Determine which table to update based on postID prefix
    if (strpos($postID, 'POST') === 0) { // Social Post
        $tableToUpdate = 'posts';
        $idColumn = 'postID';
        $titleColumn = 'postTitle';
        $descColumn = 'postDesc';
        $catIdColumn = 'catID';
        
        $sql = "UPDATE $tableToUpdate SET $titleColumn = ?, $descColumn = ?, $catIdColumn = ? WHERE $idColumn = ?";
        $bind_types = "ssss";
        $bind_params = [$postTitle, $postDesc, $catID, $postID];
        error_log("update_post.php: Detected Social Post ID: $postID. Updating 'posts' table.");

    } elseif (strpos($postID, 'ACP') === 0) { // Targeted Post
        $tableToUpdate = 'all_categories_post';
        $idColumn = 'acpID';
        $titleColumn = 'acpTitle';
        $descColumn = 'acpDesc';
        $catIdColumn = 'catID'; // This should be 'catID' in all_categories_post
        
        $sql = "UPDATE $tableToUpdate SET $titleColumn = ?, $descColumn = ?, $catIdColumn = ?, target_frID = ?, target_pgID = ?, target_clID = ? WHERE $idColumn = ?";
        $bind_types = "sssssss"; // postTitle, postDesc, catID, target_frID, target_pgID, target_clID, acpID
        // Parameters for binding (ensure order matches SQL placeholders)
        $bind_params = [$postTitle, $postDesc, $catID, $target_frID, $target_pgID, $target_clID, $postID];
        error_log("update_post.php: Detected Targeted Post ID: $postID. Updating 'all_categories_post' table.");

    } else {
        $response['status'] = "error";
        $response['message'] = "Invalid Post ID format. Cannot determine post type for update.";
        error_log("update_post.php: Invalid Post ID format for update: $postID.");
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Prepare and execute the UPDATE statement
    $stmt = $conn->prepare($sql);
    if ($stmt === false) {
        error_log("update_post.php: Failed to prepare statement for $tableToUpdate: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare update statement for $tableToUpdate.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Bind parameters dynamically
    // Using call_user_func_array with references is robust for variable arguments
    $ref_params = [];
    foreach ($bind_params as $key => $value) {
        $ref_params[$key] = &$bind_params[$key]; // Create references for bind_param
    }
    // Check if there are parameters to bind before calling bind_param
    if (!empty($bind_params)) {
        call_user_func_array([$stmt, 'bind_param'], array_merge([$bind_types], $ref_params));
    }


    error_log("update_post.php: Final SQL: $sql");
    error_log("update_post.php: Final bind types: $bind_types");
    error_log("update_post.php: Final bind params (count: " . count($bind_params) . "): " . print_r($bind_params, true));


    if ($stmt->execute()) {
        $affectedRows = $stmt->affected_rows;
        if ($affectedRows > 0) {
            $response['status'] = "success";
            $response['message'] = "Post main details updated successfully for post ID $postID in $tableToUpdate.";
            error_log("update_post.php: Post $postID main details updated in $tableToUpdate. Affected rows: $affectedRows.");
        } else {
            $response['status'] = "error";
            $response['message'] = "Post not found or no changes made to main details for post ID $postID.";
            error_log("update_post.php: No rows affected for postID $postID in $tableToUpdate. Possibly not found or no changes.");
        }
    } else {
        $response['status'] = "error";
        $response['message'] = "Failed to update post main details in $tableToUpdate: " . $stmt->error;
        error_log("update_post.php: Error executing statement for $tableToUpdate: " . $stmt->error);
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST is allowed.";
    error_log("update_post.php: Invalid request method: " . $_SERVER['REQUEST_METHOD']);
}

echo json_encode($response);
$conn->close();

?>
