<?php

ini_set('display_errors', 1); // For debugging: display errors. Set to 0 for production.
ini_set('display_startup_errors', 1); // For debugging: display startup errors. Set to 0 for production.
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

// Helper function to get target entity names (re-used from get_all_school_posts.php)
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
    $trID = $_GET['trID'] ?? '';
    $schID = $_GET['schID'] ?? '';

    if (empty($trID) || empty($schID)) {
        $response['status'] = "error";
        $response['message'] = "Teacher ID and School ID are required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $all_teacher_posts = []; // This will hold the combined and grouped posts

    // --- 1. Fetch Social Posts created by this teacher (from 'posts' table) ---
    // Select all fields needed by FetchedPost, including placeholders for targeting fields
    $social_posts_sql = "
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
            NULL AS target_frID,    -- Placeholder for targeting fields
            NULL AS target_pgID,
            NULL AS target_clID,
            pd.pdID, 
            pd.pdType, 
            pd.pdContent, 
            pd.pdOrder
        FROM posts p
        JOIN teacher t ON p.trID = t.trID
        JOIN category c ON p.catID = c.catID 
        LEFT JOIN postdetail pd ON p.postID = pd.postID
        WHERE p.trID = ? AND p.schID = ? AND p.postStatus = 'Active'
    ";

    // --- 2. Fetch Targeted Posts created by this teacher (from 'all_categories_post' table) ---
    // Alias acpID to postID, acpTitle to postTitle, etc., for consistency
    $targeted_posts_sql = "
        SELECT 
            acp.acpID AS postID, 
            acp.trID,
            t.trName AS teacherName,
            acp.catID,
            c.catName AS categoryName, 
            acp.acpTitle AS postTitle, 
            acp.acpDesc AS postDesc, 
            acp.acpStatus AS postStatus, -- Assuming this field is for postStatus
            acp.acpCreatedDate AS postCreated, 
            acp.schID,
            acp.target_frID,    -- Actual targeting fields
            acp.target_pgID,
            acp.target_clID,
            pd.pdID, 
            pd.pdType, 
            pd.pdContent, 
            pd.pdOrder
        FROM all_categories_post acp
        JOIN teacher t ON acp.trID = t.trID
        JOIN category c ON acp.catID = c.catID 
        LEFT JOIN postdetail pd ON acp.acpID = pd.postID -- Link to postdetail using acpID
        WHERE acp.trID = ? AND acp.schID = ? AND acp.acpStatus = 'Active'
    ";

    // Combine both queries using UNION ALL
    // The columns in both SELECT statements must match in number and type.
    $union_sql = "
        SELECT * FROM (
            ($social_posts_sql)
            UNION ALL
            ($targeted_posts_sql)
        ) AS combined_teacher_posts
        ORDER BY postCreated DESC, pdOrder ASC
    ";

    $stmt_union = $conn->prepare($union_sql);
    if ($stmt_union === false) {
        error_log("get_teacher_posts.php: Failed to prepare UNION statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare combined query.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Bind parameters for both parts of the UNION
    // The trID and schID appear twice in the UNIONed query
    $stmt_union->bind_param("ssss", $trID, $schID, $trID, $schID); 
    $stmt_union->execute();
    $result_union = $stmt_union->get_result();

    $groupedPosts = []; // Use this to aggregate post details and targeting per postID

    while ($row = $result_union->fetch_assoc()) {
        $postID = $row['postID'];

        // If this is the first row for a post, initialize its entry
        if (!isset($groupedPosts[$postID])) {
            $groupedPosts[$postID] = [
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
                'details' => [], // Initialize details array
                'targeting' => [] // Initialize targeting array
            ];

            // If it's a targeted post, add its targeting details
            // Check if any of the target IDs are not null to determine if it's targeted
            if ($row['target_frID'] || $row['target_pgID'] || $row['target_clID']) {
                if ($row['target_frID']) {
                    $groupedPosts[$postID]['targeting'][] = [
                        'targetType' => 'Franchise',
                        'targetEntityID' => $row['target_frID'],
                        'targetEntityName' => getTargetEntityName($conn, 'Franchise', $row['target_frID'])
                    ];
                }
                if ($row['target_pgID']) {
                    $groupedPosts[$postID]['targeting'][] = [
                        'targetType' => 'Program',
                        'targetEntityID' => $row['target_pgID'],
                        'targetEntityName' => getTargetEntityName($conn, 'Program', $row['target_pgID'])
                    ];
                }
                if ($row['target_clID']) {
                    $groupedPosts[$postID]['targeting'][] = [
                        'targetType' => 'Class',
                        'targetEntityID' => $row['target_clID'],
                        'targetEntityName' => getTargetEntityName($conn, 'Class', $row['target_clID'])
                    ];
                }
            }
        }

        // Add post details (text/image blocks) for the current post
        // Only add if pdID is not null (meaning a detail row exists for this post)
        if ($row['pdID'] !== null) {
            $groupedPosts[$postID]['details'][] = [
                'pdID' => $row['pdID'],
                'pdType' => $row['pdType'],
                'pdContent' => $row['pdContent'],
                'pdOrder' => (int)$row['pdOrder']
            ];
        }
    }

    // Convert the associative array (grouped by postID) back to an indexed array
    foreach ($groupedPosts as $post) {
        $all_teacher_posts[] = $post;
    }

    // Sort the final list by postCreated date descending
    usort($all_teacher_posts, function($a, $b) {
        return strtotime($b['postCreated']) - strtotime($a['postCreated']);
    });


    if (!empty($all_teacher_posts)) {
        $response['status'] = "success";
        $response['message'] = "Teacher's posts fetched successfully.";
        $response['posts'] = $all_teacher_posts;
    } else {
        $response['status'] = "success"; // Changed to success if no posts
        $response['message'] = "No active posts found for this teacher in this school.";
        $response['posts'] = [];
    }

    $stmt_union->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response);
$conn->close();

?>
