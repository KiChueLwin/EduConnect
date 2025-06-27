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
    $excludeCatName = $_GET['excludeCatName'] ?? ''; // Category name to exclude

    if (empty($schID)) {
        $response['status'] = "error";
        $response['message'] = "School ID is required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $posts = array();

    $sql = "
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
            pd.pdID,
            pd.pdType,
            pd.pdContent,
            pd.pdOrder
        FROM posts p
        JOIN teacher t ON p.trID = t.trID
        JOIN category c ON p.catID = c.catID
        LEFT JOIN postdetail pd ON p.postID = pd.postID
        WHERE p.schID = ? AND p.postStatus = 'Active'
    ";

    $params = "s";
    $values = [$schID];

    if (!empty($excludeCatName)) {
        $sql .= " AND c.catName <> ?"; // Filter by category name
        $params .= "s";
        $values[] = $excludeCatName;
    }

    $sql .= " ORDER BY p.postCreated DESC, pd.pdOrder ASC";

    $stmt = $conn->prepare($sql);
    if ($stmt === false) {
        error_log("get_posts_excluding_category.php: Failed to prepare statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare query.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param($params, ...$values);
    $stmt->execute();
    $result = $stmt->get_result();

    $groupedPosts = [];

    while ($row = $result->fetch_assoc()) {
        $postID = $row['postID'];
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
                'details' => []
            ];
        }

        if ($row['pdID'] !== null) {
            $groupedPosts[$postID]['details'][] = [
                'pdID' => $row['pdID'],
                'pdType' => $row['pdType'],
                'pdContent' => $row['pdContent'],
                'pdOrder' => (int)$row['pdOrder']
            ];
        }
    }

    foreach ($groupedPosts as $post) {
        $posts[] = $post;
    }

    if (!empty($posts)) {
        $response['status'] = "success";
        $response['message'] = "Filtered posts fetched successfully.";
        $response['posts'] = $posts;
    } else {
        $response['status'] = "error";
        $response['message'] = "No active posts found matching criteria.";
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response);
$conn->close();

?>
