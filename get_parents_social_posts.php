<?php
// get_parents_social_posts.php - Place this in C:\xampp\htdocs\CommunicationBookAPI\

header('Content-Type: application/json'); // Set header to indicate JSON response

// Include your database connection file
require_once 'db_connect.php';

$response = array();

// Check if required GET parameters are set
if (isset($_GET['parent_id']) && isset($_GET['school_id'])) {
    $parent_id = $_GET['parent_id'];
    $school_id = $_GET['school_id'];

    // SQL query to fetch posts for the given school ID and 'Active' status
    // Joins 'teacher', 'category', 'postimg', and now 'user_post_read_status' to determine 'isRead' status
    $sql = "
        SELECT
            p.postID,
            p.trID,
            p.catID,
            p.postTitle,
            p.postDesc,
            p.postCreated,
            p.postStatus,
            p.schID,
            t.trName AS teacherName,
            c.catName AS categoryName,
            pi.piTitle AS postingTitle,
            pi.piDesc AS postingDesc,
            pi.piImg AS postingImg,
            -- Determine if the post has been read by this parent using the user_post_read_status table
            CASE WHEN uprs.postID IS NOT NULL THEN TRUE ELSE FALSE END AS isRead
        FROM
            posts p
        LEFT JOIN
            teacher t ON p.trID = t.trID
        LEFT JOIN
            category c ON p.catID = c.catID
        LEFT JOIN
            postimg pi ON p.postID = pi.postID
        LEFT JOIN
            user_post_read_status uprs ON p.postID = uprs.postID AND uprs.userID = ? AND uprs.userType = 'Parent' -- <--- Uses your specified table and columns
        WHERE
            p.schID = ? AND p.postStatus = 'Active'
        ORDER BY
            p.postCreated DESC
    ";

    // Prepare the SQL statement to prevent SQL injection
    if ($stmt = $conn->prepare($sql)) {
        // Bind parameters: parent_id (s), school_id (s)
        $stmt->bind_param("ss", $parent_id, $school_id);
        $stmt->execute();
        $result = $stmt->get_result();

        $posts = array();
        if ($result->num_rows > 0) {
            while ($row = $result->fetch_assoc()) {
                // PHP converts SQL's TRUE/FALSE (1/0) to actual booleans in some contexts,
                // but explicitly casting to boolean here ensures consistency for Kotlin.
                // The 'isRead' column from the query will be 1 or 0, which (bool) handles correctly.
                $row['isRead'] = (bool)$row['isRead']; // Ensure it's a boolean for Kotlin

                // Ensure 'details' and 'targeting' fields are present for FetchedPost consistency, even if empty for summary
                // These are usually fetched in PostDetailActivity, not here for summary cards.
                $row['details'] = [];
                $row['targeting'] = [];

                $posts[] = $row;
            }
            $response['status'] = "success";
            $response['message'] = "Social posts fetched successfully.";
            $response['posts'] = $posts;
        } else {
            $response['status'] = "success";
            $response['message'] = "No social posts found for school ID: " . $school_id . " or no active posts.";
            $response['posts'] = [];
        }
        $stmt->close();
    } else {
        $response['status'] = "error";
        $response['message'] = "SQL statement preparation failed: " . $conn->error;
        $response['posts'] = [];
    }
} else {
    $response['status'] = "error";
    $response['message'] = "Required parameters (parent_id, school_id) are missing.";
    $response['posts'] = [];
}

$conn->close();
echo json_encode($response);

?>