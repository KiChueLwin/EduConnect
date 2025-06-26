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

    // 1. Fetch main post details
    $stmt_post = $conn->prepare("
        SELECT 
            p.postID, 
            p.trID,
            p.catID,
            p.postTitle, 
            p.postDesc, 
            p.postStatus,
            p.postCreated,
            p.schID,
            c.catName AS categoryName,
            t.trName AS teacherName
        FROM posts p
        JOIN category c ON p.catID = c.catID
        JOIN teacher t ON p.trID = t.trID
        WHERE p.postID = ?
    ");

    if ($stmt_post === false) {
        error_log("get_post_by_id.php: Failed to prepare post statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare post query.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt_post->bind_param("s", $postID);
    $stmt_post->execute();
    $result_post = $stmt_post->get_result();

    if ($result_post->num_rows > 0) {
        $row_post = $result_post->fetch_assoc();
        $postData = [
            'postID' => $row_post['postID'],
            'trID' => $row_post['trID'],
            'catID' => $row_post['catID'],
            'postTitle' => $row_post['postTitle'],
            'postDesc' => $row_post['postDesc'],
            'postStatus' => $row_post['postStatus'],
            'postCreated' => $row_post['postCreated'],
            'schID' => $row_post['schID'],
            'categoryName' => $row_post['categoryName'],
            'teacherName' => $row_post['teacherName'],
            'details' => [] // Initialize details array
        ];

        // 2. Fetch post details (content blocks)
        $stmt_details = $conn->prepare("SELECT pdID, pdType, pdContent, pdOrder FROM postdetail WHERE postID = ? ORDER BY pdOrder ASC");
        if ($stmt_details === false) {
            error_log("get_post_by_id.php: Failed to prepare postdetail statement for postID " . $postID . ": " . $conn->error);
        } else {
            $stmt_details->bind_param("s", $postID);
            $stmt_details->execute();
            $result_details = $stmt_details->get_result();

            while ($row_detail = $result_details->fetch_assoc()) {
                $postData['details'][] = $row_detail;
            }
            $stmt_details->close();
        }

        $response['status'] = "success";
        $response['message'] = "Post fetched successfully.";
        $response['post'] = $postData; // Single post object
    } else {
        $response['status'] = "error";
        $response['message'] = "Post not found.";
    }

    $stmt_post->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response);
$conn->close();

?>
