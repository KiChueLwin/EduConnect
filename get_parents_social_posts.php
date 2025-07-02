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
    // Joins 'teacher', 'category', and 'postimg' to get image details
    $sql = "
        SELECT
            p.postID,
            p.postTitle,
            p.postDesc,
            p.postCreated,      
            p.postStatus,
            t.trName,            
            c.catName,           
            pi.piTitle AS postingTitle, 
            pi.piDesc AS postingDesc,   
            pi.piImg AS postingImg      
        FROM
            posts p
        LEFT JOIN
            teacher t ON p.trID = t.trID  
        LEFT JOIN
            category c ON p.catID = c.catID
        LEFT JOIN
            postimg pi ON p.postID = pi.postID 
        WHERE
            p.schID = ? AND p.postStatus = 'Active'
        ORDER BY
            p.postCreated DESC
    ";

    // Prepare the SQL statement to prevent SQL injection
    if ($stmt = $conn->prepare($sql)) {
        $stmt->bind_param("s", $school_id); // Bind the school_id parameter (s for string)
        $stmt->execute();
        $result = $stmt->get_result();

        $posts = array();
        if ($result->num_rows > 0) {
            // Fetch all rows and add to the posts array
            while ($row = $result->fetch_assoc()) {
                $posts[] = $row;
            }
            // --- This part now matches your Kotlin PostsResponse structure ---
            $response['status'] = "success"; // Kotlin expects 'status' as a string
            $response['message'] = "Social posts fetched successfully.";
            $response['posts'] = $posts;    // Kotlin expects a 'posts' array
        } else {
            // No posts found, but the API call itself was successful
            $response['status'] = "success"; 
            $response['message'] = "No social posts found for school ID: " . $school_id . " or no active posts.";
            $response['posts'] = []; // Ensure 'posts' array is present, even if empty
        }
        $stmt->close(); // Close the statement
    } else {
        // Error in preparing the SQL statement
        $response['status'] = "error"; 
        $response['message'] = "SQL statement preparation failed: " . $conn->error;
        $response['posts'] = []; // Ensure 'posts' array is present on error
    }
} else {
    // Missing required GET parameters
    $response['status'] = "error"; 
    $response['message'] = "Required parameters (parent_id, school_id) are missing.";
    $response['posts'] = []; // Ensure 'posts' array is present on error
}

$conn->close(); // Close the database connection
echo json_encode($response); // Output the JSON response

?>