<?php
$plaintext_password = "admin"; 
$hashed_password = password_hash($plaintext_password, PASSWORD_DEFAULT);
echo "Copy this hashed password: " . $hashed_password;
?>