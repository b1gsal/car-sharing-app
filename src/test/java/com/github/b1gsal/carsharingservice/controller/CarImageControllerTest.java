package com.github.b1gsal.carsharingservice.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.webAppContextSetup;

import com.github.b1gsal.carsharingservice.config.CustomMySqlContainer;
import com.github.b1gsal.carsharingservice.dto.car.CarResponseDto;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.context.WebApplicationContext;
import tools.jackson.databind.ObjectMapper;

@Sql(scripts = {
        "classpath:database/cars/clean-cars-table.sql",
        "classpath:database/cars/add-two-cars.sql"
}, executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD)
@Sql(scripts = "classpath:database/cars/clean-cars-table.sql",
        executionPhase = Sql.ExecutionPhase.AFTER_TEST_METHOD)
class CarImageControllerTest extends CustomMySqlContainer {
    private static final byte[] PNG =
            {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 13, 'I', 'H', 'D', 'R'};
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 16};
    private static final String IMAGE_URL_PATTERN = "^/images/[0-9a-f-]{36}\\.(png|jpg|webp)$";

    private static MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @BeforeAll
    static void beforeAll(@Autowired WebApplicationContext applicationContext) {
        mockMvc = webAppContextSetup(applicationContext)
                .apply(springSecurity())
                .build();
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    @DisplayName("Upload PNG - should store it and serve it publicly with long caching")
    void uploadImage_validPng_shouldStoreAndServe() throws Exception {
        CarResponseDto car = upload(1L, new MockMultipartFile("file", "my car.png", "image/png", PNG));

        assertThat(car.imageUrl()).matches(IMAGE_URL_PATTERN).endsWith(".png").doesNotContain("my car");

        mockMvc.perform(get(car.imageUrl()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/png"))
                .andExpect(header().string("Cache-Control", "max-age=31536000, public, immutable"))
                .andExpect(content().bytes(PNG));
        mockMvc.perform(get("/cars/1"))
                .andExpect(jsonPath("$.imageUrl").value(car.imageUrl()));
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    @DisplayName("Upload - type comes from the content, not the name or Content-Type")
    void uploadImage_jpegNamedPng_shouldBeStoredAsJpeg() throws Exception {
        CarResponseDto car = upload(1L, new MockMultipartFile("file", "photo.png", "image/png", JPEG));

        assertThat(car.imageUrl()).endsWith(".jpg");
        mockMvc.perform(get(car.imageUrl()))
                .andExpect(header().string("Content-Type", "image/jpeg"));
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    @DisplayName("Replace image - should serve the new one and delete the old file")
    void uploadImage_replace_shouldDeleteOldFile() throws Exception {
        CarResponseDto first = upload(1L, new MockMultipartFile("file", "a.png", "image/png", PNG));
        CarResponseDto second = upload(1L, new MockMultipartFile("file", "b.jpg", "image/jpeg", JPEG));

        assertThat(second.imageUrl()).isNotEqualTo(first.imageUrl());
        mockMvc.perform(get(first.imageUrl())).andExpect(status().isNotFound());
        mockMvc.perform(get(second.imageUrl())).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    @DisplayName("Upload non-image disguised as PNG - should return 415")
    void uploadImage_wrongContent_shouldReturnUnsupportedMediaType() throws Exception {
        MockMultipartFile fake = new MockMultipartFile(
                "file", "car.png", "image/png", "<svg xmlns='http://www.w3.org/2000/svg'/>".getBytes());

        mockMvc.perform(multipart("/cars/1/image").file(fake))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(content().string("Only JPEG, PNG and WebP images are supported."));
        mockMvc.perform(get("/cars/1")).andExpect(jsonPath("$.imageUrl").doesNotExist());
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    @DisplayName("Upload more than 5 MB - should return 413")
    void uploadImage_tooLarge_shouldReturnContentTooLarge() throws Exception {
        byte[] big = Arrays.copyOf(PNG, 5 * 1024 * 1024 + 1);

        mockMvc.perform(multipart("/cars/1/image").file(new MockMultipartFile("file", "big.png", "image/png", big)))
                .andExpect(status().isContentTooLarge())
                .andExpect(content().string("Images can be at most 5 MB."));
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    @DisplayName("Upload empty file - should return 400")
    void uploadImage_empty_shouldReturnBadRequest() throws Exception {
        mockMvc.perform(multipart("/cars/1/image").file(new MockMultipartFile("file", "x.png", "image/png", new byte[0])))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Choose an image to upload."));
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    @DisplayName("Upload as customer - should return 403")
    void uploadImage_customer_shouldReturnForbidden() throws Exception {
        mockMvc.perform(multipart("/cars/1/image").file(new MockMultipartFile("file", "a.png", "image/png", PNG)))
                .andExpect(status().isForbidden());
        mockMvc.perform(delete("/cars/1/image"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Upload anonymously - should return 401")
    void uploadImage_anonymous_shouldReturnUnauthorized() throws Exception {
        mockMvc.perform(multipart("/cars/1/image").file(new MockMultipartFile("file", "a.png", "image/png", PNG)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    @DisplayName("Upload for unknown car - should return 404")
    void uploadImage_unknownCar_shouldReturnNotFound() throws Exception {
        mockMvc.perform(multipart("/cars/999/image").file(new MockMultipartFile("file", "a.png", "image/png", PNG)))
                .andExpect(status().isNotFound());
    }

    @Test
    @WithMockUser(roles = "MANAGER")
    @DisplayName("Delete image - should clear imageUrl and remove the file")
    void deleteImage_shouldClearAndRemoveFile() throws Exception {
        CarResponseDto car = upload(1L, new MockMultipartFile("file", "a.png", "image/png", PNG));

        mockMvc.perform(delete("/cars/1/image"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageUrl").doesNotExist());
        mockMvc.perform(get(car.imageUrl())).andExpect(status().isNotFound());
        // Deleting again is harmless
        mockMvc.perform(delete("/cars/1/image")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Get unknown or malformed image keys - should never leave the image directory")
    void getImage_unknownOrTraversal_shouldReturnNotFound() throws Exception {
        mockMvc.perform(get("/images/3f2c8a1e-0000-4000-8000-000000000000.png"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/images/application.properties"))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/images/..%2F..%2Fpom.xml"))
                .andExpect(result -> assertThat(result.getResponse().getStatus()).isBetween(400, 404));
    }

    private CarResponseDto upload(Long carId, MockMultipartFile file) throws Exception {
        String json = mockMvc.perform(multipart("/cars/" + carId + "/image").file(file))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return objectMapper.readValue(json, CarResponseDto.class);
    }
}
