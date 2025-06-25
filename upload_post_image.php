<?php

ini_set('display_errors', 0); // Keep this at 0 for production for security
ini_set('display_startup_errors', 0);
error_reporting(E_ALL);

header("Content-Type: application/json");

$response = array();
$upload_dir = 'uploads/posts/'; // IMPORTANT: Adjust this path as needed
$api_root_path = '/CommunicationBookAPI/'; // IMPORTANT: Adjust this to your actual API root path

if (!is_dir($upload_dir)) {
    if (!mkdir($upload_dir, 0755, true)) {
        $response['status'] = "error";
        $response['message'] = "Upload directory does not exist and could not be created.";
        error_log("Failed to create upload directory: " . $upload_dir);
        echo json_encode($response);
        exit();
    }
}
if (!is_writable($upload_dir)) {
    $response['status'] = "error";
    $response['message'] = "Upload directory is not writable. Check permissions for " . $upload_dir;
    error_log("Upload directory is not writable: " . $upload_dir);
    echo json_encode($response);
    exit();
}

if ($_SERVER['REQUEST_METHOD'] === 'POST' && isset($_FILES['image'])) {
    $file = $_FILES['image'];

    // --- DEBUGGING START ---
    error_log("Received file name: " . ($file['name'] ?? 'N/A'));
    error_log("Received file type (MIME, from client): " . ($file['type'] ?? 'N/A')); // This is the problematic 'image/*'
    error_log("Received file error code: " . ($file['error'] ?? 'N/A'));
    error_log("Received file size: " . ($file['size'] ?? 'N/A'));
    // --- DEBUGGING END ---

    if ($file['error'] !== UPLOAD_ERR_OK) {
        $response['status'] = "error";
        $response['message'] = "File upload error: " . $file['error'];
        error_log("File upload error: " . $file['error'] . " for file " . ($file['name'] ?? 'unknown'));
        echo json_encode($response);
        exit();
    }

    // --- NEW: More robust MIME type detection ---
    $finfo = finfo_open(FILEINFO_MIME_TYPE);
    $detected_mime_type = finfo_file($finfo, $file['tmp_name']);
    finfo_close($finfo);

    error_log("Detected file type (PHP finfo_file): " . $detected_mime_type); // Log the actually detected type

    $allowed_types = ['image/jpeg', 'image/png', 'image/gif'];

    // Check if the detected MIME type is in allowed types
    if (!in_array($detected_mime_type, $allowed_types)) {
        $response['status'] = "error";
        $response['message'] = "Invalid file type. Only JPG, PNG, and GIF are allowed. Detected: " . $detected_mime_type;
        error_log("Invalid file type: " . $detected_mime_type . " for file " . ($file['name'] ?? 'unknown'));
        echo json_encode($response);
        exit();
    }
    // --- END NEW MIME TYPE DETECTION ---

    $max_file_size = 5 * 1024 * 1024; // 5 MB
    if ($file['size'] > $max_file_size) {
        $response['status'] = "error";
        $response['message'] = "File size exceeds the maximum limit (5MB).";
        error_log("File size too large: " . $file['size'] . " bytes for file " . ($file['name'] ?? 'unknown'));
        echo json_encode($response);
        exit();
    }

    $file_extension = pathinfo($file['name'], PATHINFO_EXTENSION);
    $unique_filename = uniqid('post_img_') . '.' . $file_extension;
    $destination_path = $upload_dir . $unique_filename;

    if (move_uploaded_file($file['tmp_name'], $destination_path)) {
        $base_url = (isset($_SERVER['HTTPS']) && $_SERVER['HTTPS'] === 'on' ? "https" : "http") . "://" . $_SERVER['HTTP_HOST'];
        $image_url = $base_url . $api_root_path . $upload_dir . $unique_filename;

        $response['status'] = "success";
        $response['message'] = "Image uploaded successfully.";
        $response['image_url'] = $image_url;
        $response['filename'] = $unique_filename;
        error_log("Image uploaded successfully: " . $image_url);

    } else {
        $response['status'] = "error";
        $response['message'] = "Failed to move uploaded file.";
        error_log("Failed to move uploaded file from " . ($file['tmp_name'] ?? 'N/A') . " to " . $destination_path);
    }
} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request or no file uploaded.";
    error_log("Invalid request method or no file uploaded. Method: " . $_SERVER['REQUEST_METHOD'] . ", FILES empty: " . (empty($_FILES) ? 'Yes' : 'No'));
}

echo json_encode($response);

?>
