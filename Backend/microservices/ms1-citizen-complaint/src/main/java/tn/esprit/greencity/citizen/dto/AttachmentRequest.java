package tn.esprit.greencity.citizen.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record AttachmentRequest(
        @NotBlank(message = "File URL is required")
        @Size(max = 500, message = "File URL must not exceed 500 characters")
        @Pattern(
                regexp = "^https?://([A-Za-z0-9-]+\\.)*[A-Za-z0-9-]+(:\\d{1,5})?(/\\S*)?$",
                message = "File URL must be a valid http(s) URL"
        )
        String fileUrl,

        @NotBlank(message = "File type is required")
        @Pattern(
                regexp = "^(image/jpeg|image/png|application/pdf)$",
                message = "File type must be one of: image/jpeg, image/png, application/pdf"
        )
        String fileType
) {
}
