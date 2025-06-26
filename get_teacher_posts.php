<?php

// For production: set display_errors to 0
ini_set('display_errors', 0);
ini_set('display_startup_errors', 0);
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

if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    $trID = $_GET['trID'] ?? '';
    $schID = $_GET['schID'] ?? '';
    $postStatus = 'Active'; // Only fetch active posts

    if (empty($trID) || empty($schID)) {
        $response['status'] = "error";
        $response['message'] = "Teacher ID and School ID are required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Fetch posts created by the specific teacher for the given school and status
    $posts = [];
    $stmt_posts = $conn->prepare("
        SELECT 
            p.postID, 
            p.postTitle, 
            p.postDesc, 
            p.postCreated,
            c.catName AS categoryName, -- Fetch category name for display
            t.trName AS teacherName   -- Fetch teacher name (though it's the logged-in teacher, useful for consistency)
        FROM posts p
        JOIN category c ON p.catID = c.catID
        JOIN teacher t ON p.trID = t.trID
        WHERE p.trID = ? AND p.schID = ? AND p.postStatus = ?
        ORDER BY p.postCreated DESC
    ");

    if ($stmt_posts === false) {
        error_log("get_teacher_posts.php: Failed to prepare posts statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare posts query.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt_posts->bind_param("sss", $trID, $schID, $postStatus);
    $stmt_posts->execute();
    $result_posts = $stmt_posts->get_result();

    if ($result_posts->num_rows === 0) {
        $response['status'] = "success";
        $response['message'] = "No active posts found for this teacher in this school.";
        $response['posts'] = [];
        echo json_encode($response);
        $stmt_posts->close();
        $conn->close();
        exit();
    }

    while ($row_post = $result_posts->fetch_assoc()) {
        $current_post_id = $row_post['postID'];
        $post_details = [];

        // For each post, fetch its details from postdetail
        $stmt_details = $conn->prepare("SELECT pdID, pdType, pdContent, pdOrder FROM postdetail WHERE postID = ? ORDER BY pdOrder ASC");
        if ($stmt_details === false) {
            error_log("get_teacher_posts.php: Failed to prepare postdetail statement for postID " . $current_post_id . ": " . $conn->error);
            // Continue to next post, or handle error more strictly if needed
        } else {
            $stmt_details->bind_param("s", $current_post_id);
            $stmt_details->execute();
            $result_details = $stmt_details->get_result();

            while ($row_detail = $result_details->fetch_assoc()) {
                $post_details[] = $row_detail;
            }
            $stmt_details->close();
        }

        // Add post with its details to the main posts array
        $posts[] = [
            'postID' => $row_post['postID'],
            'trName' => $row_post['teacherName'], 
            'postTitle' => $row_post['postTitle'],
            'postDesc' => $row_post['postDesc'],
            'postCreated' => $row_post['postCreated'],
            'categoryName' => $row_post['categoryName'], 
            'details' => $post_details
        ];
    }
    $stmt_posts->close();

    $response['status'] = "success";
    $response['message'] = "Posts fetched successfully.";
    $response['posts'] = $posts;

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response);
$conn->close();

?>
