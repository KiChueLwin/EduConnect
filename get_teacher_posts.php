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
    $trID = $_GET['trID'] ?? '';
    $schID = $_GET['schID'] ?? '';

    if (empty($trID) || empty($schID)) {
        $response['status'] = "error";
        $response['message'] = "Teacher ID and School ID are required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $posts = array();

    // SQL query to fetch posts created by a specific teacher, including post details and category name, and teacher name
    // Important: Use LEFT JOIN for postdetail in case a post has no details yet
    $sql = "
        SELECT 
            p.postID, 
            p.trID,
            t.trName AS teacherName, -- Explicitly select teacherName from the teacher table
            p.catID,
            c.catName AS categoryName, 
            p.postTitle, 
            p.postDesc, 
            p.postStatus, 
            p.postCreated, 
            p.schID,
            pd.pdID, 
            pd.pdType, 
            pd.pdContent, 
            pd.pdOrder
        FROM posts p
        JOIN teacher t ON p.trID = t.trID -- Join with teacher table to get teacher name
        JOIN category c ON p.catID = c.catID 
        LEFT JOIN postdetail pd ON p.postID = pd.postID
        WHERE p.trID = ? AND p.schID = ? AND p.postStatus = 'Active' -- Filter by active status
        ORDER BY p.postCreated DESC, pd.pdOrder ASC
    ";

    $stmt = $conn->prepare($sql);
    if ($stmt === false) {
        error_log("get_teacher_posts.php: Failed to prepare statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare query.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("ss", $trID, $schID);
    $stmt->execute();
    $result = $stmt->get_result();

    $groupedPosts = [];

    while ($row = $result->fetch_assoc()) {
        $postID = $row['postID'];
        if (!isset($groupedPosts[$postID])) {
            $groupedPosts[$postID] = [
                'postID' => $row['postID'],
                'trID' => $row['trID'],
                'teacherName' => $row['teacherName'], // Ensure teacherName is included
                'catID' => $row['catID'],
                'categoryName' => $row['categoryName'],
                'postTitle' => $row['postTitle'],
                'postDesc' => $row['postDesc'],
                'postStatus' => $row['postStatus'],
                'postCreated' => $row['postCreated'],
                'schID' => $row['schID'],
                'details' => []
            ];
        }

        // Add post details if they exist
        if ($row['pdID'] !== null) {
            $groupedPosts[$postID]['details'][] = [
                'pdID' => $row['pdID'],
                'pdType' => $row['pdType'],
                'pdContent' => $row['pdContent'],
                'pdOrder' => (int)$row['pdOrder']
            ];
        }
    }

    // Convert associative array back to indexed array
    foreach ($groupedPosts as $post) {
        $posts[] = $post;
    }

    if (!empty($posts)) {
        $response['status'] = "success";
        $response['message'] = "Posts fetched successfully.";
        $response['posts'] = $posts;
    } else {
        $response['status'] = "error";
        $response['message'] = "No active posts found for this teacher in this school.";
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response);
$conn->close();

?>
