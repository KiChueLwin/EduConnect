<?php

ini_set('display_errors', 1);
ini_set('display_startup_errors', 1);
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

// Helper function to get target entity names (from get_all_school_posts.php)
function getTargetEntityName($conn_obj, $type, $id) {
    if (!$id) return null;
    
    $tableName = '';
    $idColumn = '';
    $nameColumn = '';

    switch ($type) {
        case 'Franchise':
            $tableName = 'franchise';
            $idColumn = 'frID';
            $nameColumn = 'frName';
            break;
        case 'Program':
            $tableName = 'program'; 
            $idColumn = 'pgID';
            $nameColumn = 'pgName';
            break;
        case 'Class':
            $tableName = 'class';
            $idColumn = 'clID';
            $nameColumn = 'clName';
            break;
        default:
            return null;
    }

    $stmt_name = $conn_obj->prepare("SELECT $nameColumn FROM $tableName WHERE $idColumn = ?");
    if ($stmt_name) {
        $stmt_name->bind_param("s", $id);
        $stmt_name->execute();
        $result_name = $stmt_name->get_result();
        if ($row_name = $result_name->fetch_assoc()) {
            $stmt_name->close();
            return $row_name[$nameColumn];
        }
        $stmt_name->close();
    }
    return null;
}

if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    $schID = $_GET['schID'] ?? '';
    $frID = $_GET['frID'] ?? null; // Can be null
    $pgID = $_GET['pgID'] ?? null; // Can be null
    $clID = $_GET['clID'] ?? null; // Can be null
    $userID = $_GET['userID'] ?? ''; // Student/Parent ID for read status
    $userType = $_GET['userType'] ?? ''; // "Student" or "Parent"

    if (empty($schID) || empty($userID) || empty($userType)) {
        $response['status'] = "error";
        $response['message'] = "School ID, User ID, and User Type are required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $posts = [];
    $params = [$schID];
    $types = "s"; // For schID

    // --- Build WHERE clause for all_categories_post (Targeted Posts) ---
    // Start with school ID and active status
    $targeted_where_clause = "acp.schID = ? AND acp.acpStatus = 'Active'";
    if ($frID !== null) {
        $targeted_where_clause .= " AND (acp.target_frID = ? OR acp.target_frID IS NULL)";
        $params[] = $frID;
        $types .= "s";
    }
    if ($pgID !== null) {
        $targeted_where_clause .= " AND (acp.target_pgID = ? OR acp.target_pgID IS NULL)";
        $params[] = $pgID;
        $types .= "s";
    }
    if ($clID !== null) {
        $targeted_where_clause .= " AND (acp.target_clID = ? OR acp.target_clID IS NULL)";
        $params[] = $clID;
        $types .= "s";
    }

    // Include posts that have no specific targeting (general announcements)
    $targeted_where_clause .= " AND (acp.target_frID IS NOT NULL OR acp.target_pgID IS NOT NULL OR acp.target_clID IS NOT NULL OR (acp.target_frID IS NULL AND acp.target_pgID IS NULL AND acp.target_clID IS NULL))";


    // --- Build WHERE clause for posts (Social Posts) ---
    // Social posts are visible to everyone in the school
    $social_where_clause = "p.schID = ? AND p.postStatus = 'Active'";
    $social_params = [$schID];
    $social_types = "s";


    // Combine both queries using UNION ALL
    $sql = "
        SELECT * FROM (
            -- Targeted Posts from all_categories_post
            SELECT 
                acp.acpID AS postID,
                acp.trID,
                t.trName AS teacherName,
                acp.catID,
                c.catName AS categoryName,
                acp.acpTitle AS postTitle,
                acp.acpDesc AS postDesc,
                acp.acpStatus AS postStatus,
                acp.acpCreatedDate AS postCreated,
                acp.schID,
                acp.target_frID,
                acp.target_pgID,
                acp.target_clID
            FROM all_categories_post acp
            JOIN teacher t ON acp.trID = t.trID
            JOIN category c ON acp.catID = c.catID
            WHERE $targeted_where_clause

            UNION ALL

            -- Social Posts from posts (no specific targeting, visible to all in school)
            SELECT 
                p.postID,
                p.trID,
                t.trName AS teacherName,
                p.catID,
                c.catName AS categoryName,
                p.postTitle,
                p.postDesc,
                p.postStatus,
                p.postCreated,
                p.schID,
                NULL AS target_frID, -- Social posts don't have these specific targets
                NULL AS target_pgID,
                NULL AS target_clID
            FROM posts p
            JOIN teacher t ON p.trID = t.trID
            JOIN category c ON p.catID = c.catID
            WHERE $social_where_clause
        ) AS combined_posts
        ORDER BY postCreated DESC
    ";
    
    // Prepare the combined statement
    $stmt = $conn->prepare($sql);
    if ($stmt === false) {
        error_log("get_filtered_dashboard_posts.php: Failed to prepare statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare query.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Dynamically bind parameters based on whether frID, pgID, clID are present
    // First parameter for bind_param is the types string
    $bind_params = array_merge([$types], $params);
    $bind_params = array_merge($bind_params, [$social_types], $social_params);

    // Need to adjust bind_param for dynamic parameters for UNION ALL
    // The parameters for the first SELECT (targeted) come first, then the second (social)
    // So if frID, pgID, clID are all present, the types string will be "ssss", and params will be [schID, frID, pgID, clID]
    // The second part of the union is only "s" and [schID]
    // So the final bind_params needs to reflect the order of parameters in the constructed SQL.
    // Let's manually construct the array for bind_param to be safer.

    $all_params = [];
    $all_types = "";

    // Add params for targeted_where_clause (schID, frID, pgID, clID potentially)
    $all_params[] = &$schID;
    $all_types .= "s";
    if ($frID !== null) { $all_params[] = &$frID; $all_types .= "s"; }
    if ($pgID !== null) { $all_params[] = &$pgID; $all_types .= "s"; }
    if ($clID !== null) { $all_params[] = &$clID; $all_types .= "s"; }

    // Add params for social_where_clause (schID)
    $all_params[] = &$schID;
    $all_types .= "s";


    // Bind parameters dynamically
    // The first argument to call_user_func_array needs to be a reference to stmt and 'bind_param'
    array_unshift($all_params, $all_types); // Add types string at the beginning
    call_user_func_array([$stmt, 'bind_param'], $all_params);


    $stmt->execute();
    $result = $stmt->get_result();

    $fetchedPosts = []; // Temporary array to hold posts before adding read status
    $postIDs = []; // Collect all post IDs to check read status efficiently

    while ($row = $result->fetch_assoc()) {
        $postID = $row['postID'];
        $fetchedPosts[$postID] = $row; // Store by postID for easier detail aggregation
        $postIDs[] = $postID;
    }

    // --- Fetch post details (content blocks) for all fetched posts ---
    if (!empty($postIDs)) {
        // Create a comma-separated string of quoted post IDs for the IN clause
        $placeholders = implode(',', array_fill(0, count($postIDs), '?'));
        $detail_sql = "SELECT pdID, postID, pdType, pdContent, pdOrder FROM postdetail WHERE postID IN ($placeholders) ORDER BY pdOrder ASC";
        $stmt_details = $conn->prepare($detail_sql);

        if ($stmt_details === false) {
            error_log("get_filtered_dashboard_posts.php: Failed to prepare postdetail statement: " . $conn->error);
        } else {
            // Dynamically bind parameters for the IN clause
            $detail_bind_types = str_repeat("s", count($postIDs));
            $detail_bind_params = [];
            foreach ($postIDs as &$id) { $detail_bind_params[] = &$id; } // Reference for bind_param
            array_unshift($detail_bind_params, $detail_bind_types); // Add types string at the beginning

            call_user_func_array([$stmt_details, 'bind_param'], $detail_bind_params);
            $stmt_details->execute();
            $result_details = $stmt_details->get_result();

            while ($row_detail = $result_details->fetch_assoc()) {
                $postID_for_detail = $row_detail['postID'];
                if (isset($fetchedPosts[$postID_for_detail])) {
                    if (!isset($fetchedPosts[$postID_for_detail]['details'])) {
                        $fetchedPosts[$postID_for_detail]['details'] = [];
                    }
                    $fetchedPosts[$postID_for_detail]['details'][] = [
                        'pdID' => $row_detail['pdID'],
                        'pdType' => $row_detail['pdType'],
                        'pdContent' => $row_detail['pdContent'],
                        'pdOrder' => (int)$row_detail['pdOrder']
                    ];
                }
            }
            $stmt_details->close();
        }
    }


    // --- Determine 'isRead' status for each post ---
    // Initialize all posts as unread by default
    foreach ($fetchedPosts as $pID => $post) {
        $fetchedPosts[$pID]['isRead'] = false;
        // Also populate targeting array for consistency, since it's used in FetchedPost
        if ($post['target_frID'] || $post['target_pgID'] || $post['target_clID']) {
            $targeting_array = [];
            if ($post['target_frID']) {
                $targeting_array[] = ['targetType' => 'Franchise', 'targetEntityID' => $post['target_frID'], 'targetEntityName' => getTargetEntityName($conn, 'Franchise', $post['target_frID'])];
            }
            if ($post['target_pgID']) {
                $targeting_array[] = ['targetType' => 'Program', 'targetEntityID' => $post['target_pgID'], 'targetEntityName' => getTargetEntityName($conn, 'Program', $post['target_pgID'])];
            }
            if ($post['target_clID']) {
                $targeting_array[] = ['targetType' => 'Class', 'targetEntityID' => $post['target_clID'], 'targetEntityName' => getTargetEntityName($conn, 'Class', $post['target_clID'])];
            }
            $fetchedPosts[$pID]['targeting'] = $targeting_array;
        } else {
             $fetchedPosts[$pID]['targeting'] = []; // Ensure it's an empty array if not targeted
        }
    }

    if (!empty($postIDs)) {
        $read_status_sql = "SELECT postID FROM user_post_read_status WHERE userID = ? AND userType = ? AND postID IN ($placeholders)";
        $stmt_read_status = $conn->prepare($read_status_sql);
        if ($stmt_read_status === false) {
            error_log("get_filtered_dashboard_posts.php: Failed to prepare read status statement: " . $conn->error);
        } else {
            // Combine initial params with post IDs for binding
            $read_bind_types = "ss" . str_repeat("s", count($postIDs));
            $read_bind_params = [];
            $read_bind_params[] = &$userID;
            $read_bind_params[] = &$userType;
            foreach ($postIDs as &$id) { $read_bind_params[] = &$id; }

            array_unshift($read_bind_params, $read_bind_types); // Add types string at the beginning
            call_user_func_array([$stmt_read_status, 'bind_param'], $read_bind_params);
            
            $stmt_read_status->execute();
            $result_read_status = $stmt_read_status->get_result();

            while ($row_read_status = $result_read_status->fetch_assoc()) {
                $readPostID = $row_read_status['postID'];
                if (isset($fetchedPosts[$readPostID])) {
                    $fetchedPosts[$readPostID]['isRead'] = true;
                }
            }
            $stmt_read_status->close();
        }
    }

    // Convert associative array to indexed array for final output
    foreach ($fetchedPosts as $post) {
        $posts[] = $post;
    }
    
    // Sort the final list by postCreated date descending
    usort($posts, function($a, $b) {
        return strtotime($b['postCreated']) - strtotime($a['postCreated']);
    });


    if (!empty($posts)) {
        $response['status'] = "success";
        $response['message'] = "Filtered posts fetched successfully.";
        $response['posts'] = $posts;
    } else {
        $response['status'] = "success"; // Status should be success if no posts, not error
        $response['message'] = "No announcements available for your profile yet.";
        $response['posts'] = [];
    }

    $stmt->close(); // Close the main post fetching statement

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response);
$conn->close();

?>
