<?php

ini_set('display_errors', 1); 
ini_set('display_startup_errors', 1);
error_reporting(E_ALL);

header("Content-Type: application/json");

include 'db_connect.php'; 

$response = array();

$conn = new mysqli($servername, $username, $password, $dbname);

if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error);
    $response['status'] = "error";
    $response['message'] = "Database connection failed.";
    echo json_encode($response);
    exit();
}

// Helper function to get target entity names (unchanged)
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
    $postID = $_GET['postID'] ?? '';

    if (empty($postID)) {
        $response['status'] = "error";
        $response['message'] = "Post ID is required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $postData = null;
    $postTypeFound = null; 

    // --- Attempt 1: Fetch from 'posts' table (Social Posts) --- (unchanged, just showing context)
    $social_post_sql = "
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
            'social_post' AS postType,
            pta.targetType, 
            pta.targetEntityID
        FROM posts p
        JOIN teacher t ON p.trID = t.trID
        JOIN category c ON p.catID = c.catID
        LEFT JOIN post_target_audience pta ON p.postID = pta.postID
        WHERE p.postID = ?
    ";

    $stmt_social = $conn->prepare($social_post_sql);
    if ($stmt_social === false) { /* ... error handling ... */ }
    $stmt_social->bind_param("s", $postID);
    $stmt_social->execute();
    $result_social = $stmt_social->get_result();

    if ($result_social->num_rows > 0) {
        $postTypeFound = 'social_post';
        $fetched_rows = [];
        while($row = $result_social->fetch_assoc()) { $fetched_rows[] = $row; }
        $postData = [
            'postID' => $fetched_rows[0]['postID'],
            'trID' => $fetched_rows[0]['trID'],
            'teacherName' => $fetched_rows[0]['teacherName'],
            'catID' => $fetched_rows[0]['catID'],
            'categoryName' => $fetched_rows[0]['categoryName'],
            'postTitle' => $fetched_rows[0]['postTitle'],
            'postDesc' => $fetched_rows[0]['postDesc'],
            'postStatus' => $fetched_rows[0]['postStatus'],
            'postCreated' => $fetched_rows[0]['postCreated'],
            'schID' => $fetched_rows[0]['schID'],
            'details' => [],
            'targeting' => []
        ];

        $seenTargets = [];
        foreach($fetched_rows as $row) {
            if ($row['targetType'] !== null && $row['targetEntityID'] !== null) {
                $target_key = $row['targetType'] . '_' . $row['targetEntityID'];
                if (!isset($seenTargets[$target_key])) {
                    $postData['targeting'][] = [
                        'targetType' => $row['targetType'],
                        'targetEntityID' => $row['targetEntityID'],
                        'targetEntityName' => getTargetEntityName($conn, $row['targetType'], $row['targetEntityID'])
                    ];
                    $seenTargets[$target_key] = true;
                }
            }
        }
    }
    $stmt_social->close();

    // --- Attempt 2: If not found in 'posts', try 'all_categories_post' (Targeted Posts) --- (unchanged, just showing context)
    if ($postData === null) {
        $targeted_post_sql = "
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
                'targeted_post' AS postType,
                acp.target_frID,
                acp.target_pgID,
                acp.target_clID
            FROM all_categories_post acp
            JOIN teacher t ON acp.trID = t.trID
            JOIN category c ON acp.catID = c.catID
            WHERE acp.acpID = ?
        ";

        $stmt_targeted = $conn->prepare($targeted_post_sql);
        if ($stmt_targeted === false) { /* ... error handling ... */ }
        $stmt_targeted->bind_param("s", $postID);
        $stmt_targeted->execute();
        $result_targeted = $stmt_targeted->get_result();

        if ($result_targeted->num_rows > 0) {
            $postTypeFound = 'targeted_post';
            $row = $result_targeted->fetch_assoc();

            $postData = [
                'postID' => $row['postID'],
                'trID' => $row['trID'],
                'teacherName' => $row['teacherName'],
                'catID' => $row['catID'],
                'categoryName' => $row['categoryName'],
                'postTitle' => $row['postTitle'],
                'postDesc' => $row['postDesc'],
                'postStatus' => $row['postStatus'],
                'postCreated' => $row['postCreated'],
                'schID' => $row['schID'],
                'details' => [],
                'targeting' => []
            ];

            if ($row['target_frID']) { /* ... populate targeting ... */ }
            if ($row['target_pgID']) { /* ... populate targeting ... */ }
            if ($row['target_clID']) { /* ... populate targeting ... */ }
        }
        $stmt_targeted->close();
    }

    // --- If postData is found (from either table), fetch its post details (content blocks) ---
    if ($postData !== null) {
        // --- NEW DEBUGGING LOGS FOR POSTDETAIL ---
        error_log("get_post_by_id.php: Attempting to fetch post details for postID: $postID");
        // --- END NEW DEBUGGING LOGS ---

        $details_sql = "SELECT pdID, pdType, pdContent, pdOrder FROM postdetail WHERE postID = ? ORDER BY pdOrder ASC";
        $stmt_details = $conn->prepare($details_sql);
        if ($stmt_details === false) {
            error_log("get_post_by_id.php: Failed to prepare postdetail statement: " . $conn->error);
            $postData['details'] = []; // Ensure 'details' key exists even on error
        } else {
            $stmt_details->bind_param("s", $postID);
            $stmt_details->execute();
            $result_details = $stmt_details->get_result();
            
            // --- NEW DEBUGGING LOGS FOR POSTDETAIL FETCH RESULT ---
            error_log("get_post_by_id.php: postdetail query for $postID returned " . $result_details->num_rows . " rows.");
            // --- END NEW DEBUGGING LOGS ---

            while ($row_detail = $result_details->fetch_assoc()) {
                $postData['details'][] = [
                    'pdID' => $row_detail['pdID'],
                    'pdType' => $row_detail['pdType'],
                    'pdContent' => $row_detail['pdContent'],
                    'pdOrder' => (int)$row_detail['pdOrder']
                ];
                // --- NEW DEBUGGING LOG FOR EACH DETAIL ROW ---
                error_log("get_post_by_id.php: Added postdetail block: Type=" . $row_detail['pdType'] . ", Content='" . substr($row_detail['pdContent'], 0, 50) . "...', Order=" . $row_detail['pdOrder']);
                // --- END NEW DEBUGGING LOG ---
            }
            $stmt_details->close();
        }

        $response['status'] = "success";
        $response['message'] = "Post details fetched successfully.";
        $response['post'] = $postData;
    } else {
        $response['status'] = "error";
        $response['message'] = "Post not found for the given ID.";
        $response['post'] = null;
    }

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response);
$conn->close();

?>
