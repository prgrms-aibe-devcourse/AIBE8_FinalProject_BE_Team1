package grep.teum.domain.community.enums;

import java.util.Arrays;
import java.util.Optional;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 올릴 수 있는 사진 종류. Rekognition이 검사할 수 있는 JPG와 PNG만 받는다.
 */
@Getter
@RequiredArgsConstructor
public enum PostImageType {
    JPEG("image/jpeg", "jpg", new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}),
    PNG("image/png", "png", new byte[] {(byte) 0x89, 'P', 'N', 'G'});

    private final String contentType;
    private final String extension;
    private final byte[] signature;

    // 파일 이름과 Content-Type은 보내는 쪽이 바꿀 수 있어서 파일의 첫 바이트로 확인한다
    public static Optional<PostImageType> find(byte[] file) {
        return Arrays.stream(values()).filter(type -> type.matches(file)).findFirst();
    }

    private boolean matches(byte[] file) {
        return file.length > signature.length
                && Arrays.equals(file, 0, signature.length, signature, 0, signature.length);
    }
}
