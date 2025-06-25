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
    $schID = $_GET['schID'] ?? '';
    // Corrected category name
    $categoryName = "Social Post"; // Changed from "Social Posts"

    if (empty($schID)) {
        $response['status'] = "error";
        $response['message'] = "School ID is required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // 1. Get the catID for 'Social Post' within the given schID
    $catID = null;
    $stmt_cat = $conn->prepare("SELECT catID FROM category WHERE catName = ? AND schID = ? AND catStatus = 'Active'");
    if ($stmt_cat === false) {
        error_log("Failed to prepare category statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare category query.";
        echo json_encode($response);
        $conn->close();
        exit();
    }
    $stmt_cat->bind_param("ss", $categoryName, $schID);
    $stmt_cat->execute();
    $result_cat = $stmt_cat->get_result();
    if ($result_cat->num_rows > 0) {
        $row_cat = $result_cat->fetch_assoc();
        $catID = $row_cat['catID'];
    }
    $stmt_cat->close();

    if ($catID === null) {
        $response['status'] = "success"; // Treat as success but with no posts found for this category/school
        $response['message'] = "No 'Social Post' category found or it's inactive for this school."; // Changed message
        $response['posts'] = [];
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // 2. Fetch posts belonging to the identified catID and schID
    // Also fetch teacher's name to display in the post.
    $posts = [];
    $stmt_posts = $conn->prepare("SELECT p.postID, t.trName, p.postTitle, p.postDesc, p.postCreated FROM posts p JOIN teacher t ON p.trID = t.trID WHERE p.catID = ? AND p.schID = ? AND p.postStatus = 'Active' ORDER BY p.postCreated DESC");
    if ($stmt_posts === false) {
        error_log("Failed to prepare posts statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare posts query.";
        echo json_encode($response);
        $conn->close();
        exit();
    }
    $stmt_posts->bind_param("ss", $catID, $schID);
    $stmt_posts->execute();
    $result_posts = $stmt_posts->get_result();

    while ($row_post = $result_posts->fetch_assoc()) {
        $current_post_id = $row_post['postID'];
        $post_details = [];

        // 3. For each post, fetch its details from postdetail
        $stmt_details = $conn->prepare("SELECT pdID, pdType, pdContent, pdOrder FROM postdetail WHERE postID = ? ORDER BY pdOrder ASC");
        if ($stmt_details === false) {
            error_log("Failed to prepare postdetail statement for postID " . $current_post_id . ": " . $conn->error);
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
            'trName' => $row_post['trName'], // Included teacher name
            'postTitle' => $row_post['postTitle'],
            'postDesc' => $row_post['postDesc'],
            'postCreated' => $row_post['postCreated'],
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
