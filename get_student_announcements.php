<?php

ini_set('display_errors', 1); // For debugging: display errors. Set to 0 for production!
ini_set('display_startup_errors', 1); // For debugging: display startup errors. Set to 0 for production!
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
// This function needs to handle its own database connection or be passed the main one.
// Using the main $conn object for simplicity here.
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
    $studentID = $_GET['studentID'] ?? '';

    if (empty($schID) || empty($studentID)) {
        $response['status'] = "error";
        $response['message'] = "School ID and Student ID are required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Parameters for user_post_read_status join
    $read_status_user_id = $studentID;
    $read_status_user_type = "Student";

    // DEBUG: Log the user ID and type being used for read status
    error_log("DEBUG: Read status check for User ID: $read_status_user_id, User Type: $read_status_user_type");

    $targeted_posts_query = "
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
            acp.target_clID,
            pd.pdID,
            pd.pdType,
            pd.pdContent,
            pd.pdOrder,
            CASE
                WHEN uprs.postID IS NOT NULL THEN TRUE
                ELSE FALSE
            END AS isRead
        FROM all_categories_post acp
        JOIN teacher t ON acp.trID = t.trID
        JOIN category c ON acp.catID = c.catID
        LEFT JOIN postdetail pd ON acp.acpID = pd.postID
        LEFT JOIN user_post_read_status uprs ON acp.acpID = uprs.postID AND uprs.userID = ? AND uprs.userType = ?
        WHERE acp.schID = ?
        AND acp.acpStatus = 'Active'
        AND c.catName = 'Announcement'
    ";

    $filter_conditions = [];
    $filter_params = [];
    $filter_types = "";

    // Condition for posts with no specific target (these are effectively "public announcements" within the school)
    $filter_conditions[] = "(acp.target_frID IS NULL AND acp.target_pgID IS NULL AND acp.target_clID IS NULL)";

    // Get student's class, program, and franchise IDs
    $student_class_id = null;
    $student_program_id = null;
    $student_franchise_id = null;

    $stmt_student = $conn->prepare("SELECT clID FROM student WHERE stID = ? AND schID = ?");
    if ($stmt_student) {
        $stmt_student->bind_param("ss", $studentID, $schID);
        $stmt_student->execute();
        $result_student = $stmt_student->get_result();
        if ($row_student = $result_student->fetch_assoc()) {
            $student_class_id = $row_student['clID'];
        }
        $stmt_student->close();
    }
    error_log("DEBUG: Student CLID: " . ($student_class_id ?? "NULL")); // DEBUG log

    if ($student_class_id) {
        $filter_conditions[] = "acp.target_clID = ?";
        $filter_params[] = $student_class_id;
        $filter_types .= "s";

        // Get program ID for the student's class
        $stmt_class = $conn->prepare("SELECT pgID FROM class WHERE clID = ?");
        if ($stmt_class) {
            $stmt_class->bind_param("s", $student_class_id);
            $stmt_class->execute();
            $result_class = $stmt_class->get_result();
            if ($row_class = $result_class->fetch_assoc()) {
                $student_program_id = $row_class['pgID'];
            }
            $stmt_class->close();
        }
        error_log("DEBUG: Student PGID: " . ($student_program_id ?? "NULL")); // DEBUG log

        if ($student_program_id) {
            $filter_conditions[] = "acp.target_pgID = ?";
            $filter_params[] = $student_program_id;
            $filter_types .= "s";

            // Get franchise ID for the program
            $stmt_frapro = $conn->prepare("SELECT frID FROM frapro WHERE pgID = ?");
            if ($stmt_frapro) {
                $stmt_frapro->bind_param("s", $student_program_id);
                $stmt_frapro->execute();
                $result_frapro = $stmt_frapro->get_result();
                if ($row_frapro = $result_frapro->fetch_assoc()) {
                    $student_franchise_id = $row_frapro['frID'];
                }
                $stmt_frapro->close();
            }
            error_log("DEBUG: Student FRID: " . ($student_franchise_id ?? "NULL")); // DEBUG log
            if ($student_franchise_id) {
                $filter_conditions[] = "acp.target_frID = ?";
                $filter_params[] = $student_franchise_id;
                $filter_types .= "s";
            }
        }
    }

    // Combine filter conditions with OR
    $final_filter = "";
    if (!empty($filter_conditions)) {
        $final_filter = " AND (" . implode(" OR ", $filter_conditions) . ")";
    }
    $targeted_posts_query .= $final_filter;

    // Order by post creation, then detail order
    $targeted_posts_query .= " ORDER BY acpCreatedDate DESC, pdOrder ASC;";

    $stmt = $conn->prepare($targeted_posts_query);

    if ($stmt === false) {
        error_log("ERROR: get_student_announcements.php: Failed to prepare statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare query for announcements.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Assemble ALL parameters for binding in the correct order
    $bind_params = array_merge(
        [$read_status_user_id, $read_status_user_type, $schID], // For the initial WHERE clause and LEFT JOIN
        $filter_params // For dynamic filters based on student's class/program/franchise
    );

    // Assemble ALL types for binding
    $bind_types = "sss" . $filter_types; // 3 's' for read_status_user_id, read_status_user_type, schID

    // DEBUG: Log the final SQL and parameters before execution
    error_log("DEBUG: Final SQL Query to Execute: " . preg_replace('/\s+/', ' ', $targeted_posts_query)); // Remove excess whitespace for readability
    error_log("DEBUG: Final Bind Types: " . $bind_types);
    error_log("DEBUG: Final Bind Parameters (count: " . count($bind_params) . "): " . implode(", ", $bind_params));


    // Bind parameters dynamically using call_user_func_array with references
    if (!empty($bind_params)) {
        $ref_params = [];
        foreach ($bind_params as $key => $value) {
            $ref_params[$key] = &$bind_params[$key]; // Create references for bind_param
        }
        // Check if bind_param succeeded
        if (!call_user_func_array([$stmt, 'bind_param'], array_merge([$bind_types], $ref_params))) {
             error_log("ERROR: Failed to bind parameters: " . $stmt->error);
             $response['status'] = "error";
             $response['message'] = "Failed to bind parameters for query.";
             echo json_encode($response);
             $conn->close();
             exit();
        }
    }


    if (!$stmt->execute()) {
        error_log("ERROR: Query execution failed: " . $stmt->error);
        $response['status'] = "error";
        $response['message'] = "Failed to execute query for announcements.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $result = $stmt->get_result();

    $groupedAnnouncements = []; // Use this to aggregate post details

    while ($row = $result->fetch_assoc()) {
        $postID = $row['postID'];

        // DEBUG: Log the raw 'isRead' value coming directly from the database query result
        error_log("DEBUG: PostID: $postID, Title: {$row['postTitle']}, Raw isRead from DB result: " . var_export($row['isRead'], true));

        if (!isset($groupedAnnouncements[$postID])) {
            $groupedAnnouncements[$postID] = [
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
                'isRead' => (bool)$row['isRead'], // Convert to boolean as expected by Kotlin
                'details' => [],
                'targeting' => []
            ];

            // Add targeting details
            if ($row['target_frID']) {
                $groupedAnnouncements[$postID]['targeting'][] = [
                    'targetType' => 'Franchise',
                    'targetEntityID' => $row['target_frID'],
                    'targetEntityName' => getTargetEntityName($conn, 'Franchise', $row['target_frID'])
                ];
            }
            if ($row['target_pgID']) {
                $groupedAnnouncements[$postID]['targeting'][] = [
                    'targetType' => 'Program',
                    'targetEntityID' => $row['target_pgID'],
                    'targetEntityName' => getTargetEntityName($conn, 'Program', $row['target_pgID'])
                ];
            }
            if ($row['target_clID']) {
                $groupedAnnouncements[$postID]['targeting'][] = [
                    'targetType' => 'Class',
                    'targetEntityID' => $row['target_clID'],
                    'targetEntityName' => getTargetEntityName($conn, 'Class', $row['target_clID'])
                ];
            }
        }

        // Add post details (text/image blocks)
        if ($row['pdID'] !== null) {
            $groupedAnnouncements[$postID]['details'][] = [
                'pdID' => $row['pdID'],
                'pdType' => $row['pdType'],
                'pdContent' => $row['pdContent'],
                'pdOrder' => (int)$row['pdOrder']
            ];
        }
    }

    // Convert associative array (grouped by postID) back to indexed array for final JSON
    $final_announcements_array = [];
    foreach ($groupedAnnouncements as $announcement) {
        $final_announcements_array[] = $announcement;
    }

    // Sort the final combined list by postCreated date (descending)
    usort($final_announcements_array, function($a, $b) {
        return strtotime($b['postCreated']) - strtotime($a['postCreated']);
    });

    if (!empty($final_announcements_array)) {
        $response['status'] = "success";
        $response['message'] = "Student announcements fetched successfully.";
        $response['posts'] = $final_announcements_array;
    } else {
        $response['status'] = "success";
        $response['message'] = "No active announcements found for this student/class/program/franchise.";
        $response['posts'] = [];
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response);
$conn->close();

?>