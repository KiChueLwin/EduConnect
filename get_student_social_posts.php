<?php

// It's good practice to enable error reporting during development
// Remember to comment these out or set display_errors to 0 for production!
ini_set('display_errors', 1);
ini_set('display_startup_errors', 1);
error_reporting(E_ALL);

header("Content-Type: application/json");

include 'db_connect.php'; // Include your database connection details

$response = array();

$conn = new mysqli($servername, $username, $password, $dbname);

if ($conn->connect_error) {
    // Log database connection errors to the server's error log
    error_log("DB Connection Failed in get_student_social_posts.php: " . $conn->connect_error);
    $response['status'] = "error";
    $response['message'] = "Database connection failed.";
    echo json_encode($response);
    exit();
}

if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    // Retrieve required parameters
    $schID = $_GET['schID'] ?? '';
    $studentID = $_GET['studentID'] ?? ''; // studentID is still needed for 'isRead' even if not debugging it now

    if (empty($schID) || empty($studentID)) {
        $response['status'] = "error";
        $response['message'] = "School ID and Student ID are required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Parameters for the 'isRead' check in the LEFT JOIN
    $read_status_user_id = $studentID;
    $read_status_user_type = "Student"; // Hardcoded as this script is for students

    // SQL Query to fetch posts specifically from the 'posts' table
    // Includes joins for teacher name, category name, post details, post images, and read status
    $query = "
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
            'social_post' AS postType, -- A type identifier for the client-side
            pd.pdID,                    -- Post detail fields
            pd.pdType,
            pd.pdContent,
            pd.pdOrder,
            pi.imgID,                   -- Post image fields
            pi.imgPath,
            pi.imgOrder,
            CASE
                WHEN uprs.postID IS NOT NULL THEN TRUE
                ELSE FALSE
            END AS isRead
        FROM posts p
        JOIN teacher t ON p.trID = t.trID
        JOIN category c ON p.catID = c.catID
        LEFT JOIN postdetail pd ON p.postID = pd.postID
        LEFT JOIN postimg pi ON p.postID = pi.postID
        LEFT JOIN user_post_read_status uprs ON p.postID = uprs.postID AND uprs.userID = ? AND uprs.userType = ?
        WHERE p.schID = ?
        AND p.postStatus = 'Active'
        AND c.catName = 'Social' -- Crucial: Only fetch posts from the 'Social' category
        ORDER BY p.postCreated DESC, pd.pdOrder ASC, pi.imgOrder ASC;
    ";

    $stmt = $conn->prepare($query);

    if ($stmt === false) {
        error_log("ERROR: get_student_social_posts.php: Failed to prepare statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare query for social posts.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Bind parameters: 2 for user_post_read_status, 1 for schID
    $stmt->bind_param("sss", $read_status_user_id, $read_status_user_type, $schID);

    if (!$stmt->execute()) {
        error_log("ERROR: Query execution failed in get_student_social_posts.php: " . $stmt->error);
        $response['status'] = "error";
        $response['message'] = "Failed to execute query for social posts.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $result = $stmt->get_result();

    $groupedPosts = []; // Use this array to aggregate details and images for each post

    while ($row = $result->fetch_assoc()) {
        $postID = $row['postID'];

        // If this is the first time we encounter this postID, initialize its entry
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
                'isRead' => (bool)$row['isRead'], // Convert to boolean for Kotlin
                'details' => [], // Initialize details array
                'images' => []   // Initialize images array
            ];
        }

        // Add post details (text blocks, image references etc.)
        if ($row['pdID'] !== null) {
            // Prevent duplicate details if multiple images are present for the same post/detail combination
            $detailAlreadyAdded = false;
            foreach ($groupedPosts[$postID]['details'] as $detail) {
                if ($detail['pdID'] == $row['pdID']) {
                    $detailAlreadyAdded = true;
                    break;
                }
            }
            if (!$detailAlreadyAdded) {
                $groupedPosts[$postID]['details'][] = [
                    'pdID' => $row['pdID'],
                    'pdType' => $row['pdType'],
                    'pdContent' => $row['pdContent'],
                    'pdOrder' => (int)$row['pdOrder']
                ];
            }
        }

        // Add post images
        if ($row['imgID'] !== null) {
            // Prevent duplicate images if multiple details are present for the same post/image combination
            $imageAlreadyAdded = false;
            foreach ($groupedPosts[$postID]['images'] as $image) {
                if ($image['imgID'] == $row['imgID']) {
                    $imageAlreadyAdded = true;
                    break;
                }
            }
            if (!$imageAlreadyAdded) {
                $groupedPosts[$postID]['images'][] = [
                    'imgID' => $row['imgID'],
                    'imgPath' => $row['imgPath'],
                    'imgOrder' => (int)$row['imgOrder']
                ];
            }
        }
    }

    // Convert the associative array (grouped by postID) back to an indexed array for the final JSON output
    $final_posts_array = [];
    foreach ($groupedPosts as $post) {
        // Ensure details and images are sorted by their order fields before sending
        usort($post['details'], function($a, $b) {
            return $a['pdOrder'] - $b['pdOrder'];
        });
        usort($post['images'], function($a, $b) {
            return $a['imgOrder'] - $b['imgOrder'];
        });
        $final_posts_array[] = $post;
    }

    // Sort the final combined list by postCreated date (descending) as the primary sort
    usort($final_posts_array, function($a, $b) {
        return strtotime($b['postCreated']) - strtotime($a['postCreated']);
    });

    if (!empty($final_posts_array)) {
        $response['status'] = "success";
        $response['message'] = "Student social posts fetched successfully.";
        $response['posts'] = $final_posts_array;
    } else {
        $response['status'] = "success";
        $response['message'] = "No social posts found for this school.";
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