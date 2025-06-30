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

// Helper function to get target entity names (Franchise, Program, Class)
function getTargetEntityName($conn_obj, $type, $id) {
    if (!$id) return null; // If ID is null, return null name
    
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
            return null; // Unknown type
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
    return null; // Name not found or query failed
}


if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    $schID = $_GET['schID'] ?? '';
    $currentUserID = $_GET['currentUserID'] ?? '';
    $currentUserType = $_GET['currentUserType'] ?? '';

    if (empty($schID) || empty($currentUserID) || empty($currentUserType)) {
        $response['status'] = "error";
        $response['message'] = "School ID, Current User ID, and Current User Type are required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Initial parameters for the UNION queries (for `user_post_read_status` and `schID`)
    $common_bind_params = [$currentUserID, $currentUserType, $schID];
    $common_bind_types = "sss";

    // --- 1. Query for Social Posts (from 'posts' table) ---
    $social_posts_query_part = "
        SELECT
            p.postID AS postID,
            p.trID,
            t.trName AS teacherName,
            p.catID,
            c.catName AS categoryName,
            p.postTitle,
            p.postDesc,
            p.postStatus,
            p.postCreated,
            p.schID,
            'social_post' AS postType, -- Discriminator for combining results
            NULL AS target_frID,       -- Targeted post specific fields, null for social posts
            NULL AS target_pgID,
            NULL AS target_clID,
            pd.pdID,                 -- Post detail fields
            pd.pdType,
            pd.pdContent,
            pd.pdOrder,
            CASE
                WHEN uprs.postID IS NOT NULL THEN TRUE -- FIXED: Check for existence of uprs.postID
                ELSE FALSE
            END AS isRead
        FROM posts p
        JOIN teacher t ON p.trID = t.trID
        JOIN category c ON p.catID = c.catID
        LEFT JOIN postdetail pd ON p.postID = pd.postID -- Join for post content details
        LEFT JOIN user_post_read_status uprs ON p.postID = uprs.postID AND uprs.userID = ? AND uprs.userType = ?
        WHERE p.schID = ?
        AND p.postStatus = 'Active'
        AND c.catName = 'Social Post'
    ";

    // --- 2. Query for Targeted Posts (from 'all_categories_post' table) ---
    $targeted_posts_query_part = "
        SELECT
            acp.acpID AS postID, -- Use acpID as postID for consistency
            acp.trID,
            t.trName AS teacherName,
            acp.catID,
            c.catName AS categoryName,
            acp.acpTitle AS postTitle, -- Use acpTitle as postTitle
            acp.acpDesc AS postDesc,   -- Use acpDesc as postDesc
            acp.acpStatus AS postStatus,
            acp.acpCreatedDate AS postCreated,
            acp.schID,
            'targeted_post' AS postType, -- Discriminator
            acp.target_frID,
            acp.target_pgID,
            acp.target_clID,
            pd.pdID,                 -- Post detail fields
            pd.pdType,
            pd.pdContent,
            pd.pdOrder,
            CASE
                WHEN uprs.postID IS NOT NULL THEN TRUE -- FIXED: Check for existence of uprs.postID
                ELSE FALSE
            END AS isRead
        FROM all_categories_post acp
        JOIN teacher t ON acp.trID = t.trID
        JOIN category c ON acp.catID = c.catID
        LEFT JOIN postdetail pd ON acp.acpID = pd.postID -- Join for post content details (using acpID)
        LEFT JOIN user_post_read_status uprs ON acp.acpID = uprs.postID AND uprs.userID = ? AND uprs.userType = ?
        WHERE acp.schID = ?
        AND acp.acpStatus = 'Active'
    ";

    $targeted_filter_conditions = [];
    $targeted_filter_params = [];
    $targeted_filter_types = "";

    // Condition for posts with no specific target (these are effectively "public announcements" within the school)
    $targeted_filter_conditions[] = "(acp.target_frID IS NULL AND acp.target_pgID IS NULL AND acp.target_clID IS NULL)";

    // Add user-specific targeting logic
    if ($currentUserType === 'Teacher') {
        // A teacher can see posts they created
        $targeted_filter_conditions[] = "acp.trID = ?"; 
        $targeted_filter_params[] = $currentUserID;
        $targeted_filter_types .= "s";

        // To add logic for teachers seeing posts targeted to programs/classes they *teach*,
        // you would need to join `teacher_class_link` or similar table and add OR conditions.
        // For now, only self-created and general announcements are shown for teachers.
    } elseif ($currentUserType === 'Student') {
        // Student sees posts targeted to their class, program, or franchise
        $student_class_id = null;
        $stmt_student = $conn->prepare("SELECT clID FROM student WHERE stID = ? AND schID = ?");
        if ($stmt_student) {
            $stmt_student->bind_param("ss", $currentUserID, $schID);
            $stmt_student->execute();
            $result_student = $stmt_student->get_result();
            if ($row_student = $result_student->fetch_assoc()) {
                $student_class_id = $row_student['clID'];
            }
            $stmt_student->close();
        }

        if ($student_class_id) {
            $targeted_filter_conditions[] = "acp.target_clID = ?";
            $targeted_filter_params[] = $student_class_id;
            $targeted_filter_types .= "s";

            // Get program ID for the student's class
            $program_id = null;
            $stmt_class = $conn->prepare("SELECT pgID FROM class WHERE clID = ?");
            if ($stmt_class) {
                $stmt_class->bind_param("s", $student_class_id);
                $stmt_class->execute();
                $result_class = $stmt_class->get_result();
                if ($row_class = $result_class->fetch_assoc()) {
                    $program_id = $row_class['pgID'];
                }
                $stmt_class->close();
            }

            if ($program_id) {
                $targeted_filter_conditions[] = "acp.target_pgID = ?";
                $targeted_filter_params[] = $program_id;
                $targeted_filter_types .= "s";

                // Get franchise ID for the program
                $franchise_id = null;
                $stmt_frapro = $conn->prepare("SELECT frID FROM frapro WHERE pgID = ?");
                if ($stmt_frapro) {
                    $stmt_frapro->bind_param("s", $program_id);
                    $stmt_frapro->execute();
                    $result_frapro = $stmt_frapro->get_result();
                    if ($row_frapro = $result_frapro->fetch_assoc()) {
                        $franchise_id = $row_frapro['frID'];
                    }
                    $stmt_frapro->close();
                }
                if ($franchise_id) {
                    $targeted_filter_conditions[] = "acp.target_frID = ?";
                    $targeted_filter_params[] = $franchise_id;
                    $targeted_filter_types .= "s";
                }
            }
        }
    } elseif ($currentUserType === 'Parent') {
        // Parent sees posts targeted to any of their children's classes, programs, or franchises
        $parent_relevant_class_ids = [];
        $parent_relevant_program_ids = [];
        $parent_relevant_franchise_ids = [];

        // Get all children's class IDs
        $stmt_children_classes = $conn->prepare("SELECT clID FROM student WHERE parID = ? AND schID = ?");
        if ($stmt_children_classes) {
            $stmt_children_classes->bind_param("ss", $currentUserID, $schID);
            $stmt_children_classes->execute();
            $result_children_classes = $stmt_children_classes->get_result();
            while ($row_child_class = $result_children_classes->fetch_assoc()) {
                $parent_relevant_class_ids[] = $row_child_class['clID'];
            }
            $stmt_children_classes->close();
        }

        // Get unique program IDs from children's classes
        if (!empty($parent_relevant_class_ids)) {
            $class_placeholders_for_in = implode(',', array_fill(0, count($parent_relevant_class_ids), '?'));
            $stmt_class_programs = $conn->prepare("SELECT DISTINCT pgID FROM class WHERE clID IN ($class_placeholders_for_in)");
            if ($stmt_class_programs) {
                call_user_func_array([$stmt_class_programs, 'bind_param'], array_merge([str_repeat('s', count($parent_relevant_class_ids))], $parent_relevant_class_ids));
                $stmt_class_programs->execute();
                $result_class_programs = $stmt_class_programs->get_result();
                while ($row_pg = $result_class_programs->fetch_assoc()) {
                    $parent_relevant_program_ids[] = $row_pg['pgID'];
                }
                $stmt_class_programs->close();
            }
        }

        // Get unique franchise IDs from programs
        if (!empty($parent_relevant_program_ids)) {
            $program_placeholders_for_in = implode(',', array_fill(0, count($parent_relevant_program_ids), '?'));
            $stmt_program_franchises = $conn->prepare("SELECT DISTINCT frID FROM frapro WHERE pgID IN ($program_placeholders_for_in)");
            if ($stmt_program_franchises) {
                call_user_func_array([$stmt_program_franchises, 'bind_param'], array_merge([str_repeat('s', count($parent_relevant_program_ids))], $parent_relevant_program_ids));
                $stmt_program_franchises->execute();
                $result_program_franchises = $stmt_program_franchises->get_result();
                while ($row_fr = $result_program_franchises->fetch_assoc()) {
                    $parent_relevant_franchise_ids[] = $row_fr['frID'];
                }
                $stmt_program_franchises->close();
            }
        }
        
        // Build conditions for parent's targeted posts using IN clauses
        if (!empty($parent_relevant_class_ids)) {
            $class_placeholders_for_in = implode(',', array_fill(0, count($parent_relevant_class_ids), '?'));
            $targeted_filter_conditions[] = "acp.target_clID IN ($class_placeholders_for_in)";
            foreach($parent_relevant_class_ids as $id) { $targeted_filter_params[] = $id; $targeted_filter_types .= "s"; }
        }
        if (!empty($parent_relevant_program_ids)) {
            $program_placeholders_for_in = implode(',', array_fill(0, count($parent_relevant_program_ids), '?'));
            $targeted_filter_conditions[] = "acp.target_pgID IN ($program_placeholders_for_in)";
            foreach($parent_relevant_program_ids as $id) { $targeted_filter_params[] = $id; $targeted_filter_types .= "s"; }
        }
        if (!empty($parent_relevant_franchise_ids)) {
            $franchise_placeholders_for_in = implode(',', array_fill(0, count($parent_relevant_franchise_ids), '?'));
            $targeted_filter_conditions[] = "acp.target_frID IN ($franchise_placeholders_for_in)";
            foreach($parent_relevant_franchise_ids as $id) { $targeted_filter_params[] = $id; $targeted_filter_types .= "s"; }
        }
    }
    
    // Combine targeted filter conditions with OR
    $final_targeted_filter = "";
    if (!empty($targeted_filter_conditions)) {
        $final_targeted_filter = " AND (" . implode(" OR ", $targeted_filter_conditions) . ")";
    }
    $targeted_posts_query_part .= $final_targeted_filter;


    // --- 3. Combine both queries using UNION ALL ---
    $union_sql = "
        SELECT * FROM (
            ($social_posts_query_part)
            UNION ALL
            ($targeted_posts_query_part)
        ) AS combined_posts
        ORDER BY postCreated DESC, pdOrder ASC; -- Order by post creation, then detail order
    ";

    // Prepare the statement for the combined query
    $stmt_union = $conn->prepare($union_sql);

    if ($stmt_union === false) {
        error_log("get_all_school_posts.php: Failed to prepare UNION statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare combined query.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Assemble ALL parameters for binding in the correct order
    $bind_params = array_merge(
        $common_bind_params, // For social_posts_query_part (uprs.userID, uprs.userType, p.schID)
        $common_bind_params, // For targeted_posts_query_part (uprs.userID, uprs.userType, acp.schID)
        $targeted_filter_params // For dynamic filters in targeted_posts_query_part
    );
    
    // Assemble ALL types for binding
    $bind_types = $common_bind_types . // For social_posts_query_part
                  $common_bind_types . // For targeted_posts_query_part
                  $targeted_filter_types; // For dynamic filters

    error_log("get_all_school_posts.php: Final UNION SQL: " . $union_sql);
    error_log("get_all_school_posts.php: Final bind types: " . $bind_types);
    error_log("get_all_school_posts.php: Final bind params (count: " . count($bind_params) . "): " . print_r($bind_params, true));


    // Bind parameters dynamically using call_user_func_array with references
    if (!empty($bind_params)) {
        $ref_params = [];
        foreach ($bind_params as $key => $value) {
            $ref_params[$key] = &$bind_params[$key]; // Create references for bind_param
        }
        call_user_func_array([$stmt_union, 'bind_param'], array_merge([$bind_types], $ref_params));
    }


    $stmt_union->execute();
    $result_union = $stmt_union->get_result();

    $groupedPosts = []; // Use this to aggregate post details

    while ($row = $result_union->fetch_assoc()) {
        $postID = $row['postID'];

        // If this is the first row for a post, initialize its entry in groupedPosts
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
                'isRead' => (bool)$row['isRead'], 
                'details' => [], // Initialize details array
                'targeting' => [] // Initialize targeting array
            ];

            // If it's a targeted post, add its targeting details (only once per post)
            if ($row['postType'] === 'targeted_post') {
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
        // Check if pdID exists (meaning there are details for this row)
        if ($row['pdID'] !== null) {
            $groupedPosts[$postID]['details'][] = [
                'pdID' => $row['pdID'],
                'pdType' => $row['pdType'],
                'pdContent' => $row['pdContent'],
                'pdOrder' => (int)$row['pdOrder']
            ];
        }
    }

    // Convert associative array (grouped by postID) back to indexed array for final JSON
    $final_posts_array = [];
    foreach ($groupedPosts as $post) {
        $final_posts_array[] = $post;
    }

    // Sort the final combined list by postCreated date (descending)
    usort($final_posts_array, function($a, $b) {
        return strtotime($b['postCreated']) - strtotime($a['postCreated']);
    });

    if (!empty($final_posts_array)) {
        $response['status'] = "success";
        $response['message'] = "All school posts fetched successfully.";
        $response['posts'] = $final_posts_array;
    } else {
        $response['status'] = "success"; 
        $response['message'] = "No active posts found for this school matching your criteria.";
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
