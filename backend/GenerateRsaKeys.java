
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.util.Base64;

public class GenerateRsaKeys {

    public static void main(String[] args) throws Exception {
        Path directory = Path.of(
                System.getProperty("user.home"),
                ".drivio",
                "keys"
        );

        Files.createDirectories(directory);

        KeyPairGenerator generator =
                KeyPairGenerator.getInstance("RSA");

        generator.initialize(2048);

        KeyPair keyPair = generator.generateKeyPair();

        String privateKey = """
            -----BEGIN PRIVATE KEY-----
            %s
            -----END PRIVATE KEY-----
            """.formatted(
                Base64.getMimeEncoder(64, new byte[]{'\n'})
                        .encodeToString(keyPair.getPrivate().getEncoded())
        );

        String publicKey = """
            -----BEGIN PUBLIC KEY-----
            %s
            -----END PUBLIC KEY-----
            """.formatted(
                Base64.getMimeEncoder(64, new byte[]{'\n'})
                        .encodeToString(keyPair.getPublic().getEncoded())
        );

        Files.writeString(directory.resolve("private.pem"), privateKey);
        Files.writeString(directory.resolve("public.pem"), publicKey);

        System.out.println("Chaves RSA geradas em: " + directory);
    }
}
