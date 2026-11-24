package com.upbunify.dto;

/** Error contract consumed by the existing upload client. */
public record UploadSizeErrorResponse(int status, String message) {
}
