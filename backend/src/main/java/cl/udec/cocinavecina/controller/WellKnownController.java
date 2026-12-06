package cl.udec.cocinavecina.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
public class WellKnownController {
    private final String packageName;
    private final List<String> fingerprints;

    public WellKnownController(
        @Value("${cocinavecina.android.package-name}") String packageName,
        @Value("${cocinavecina.android.sha256-fingerprints:}") List<String> fingerprints
    ) {
        this.packageName = packageName;
        this.fingerprints = fingerprints.stream()
            .map(WellKnownController::normalize)
            .filter(f -> !f.isEmpty())
            .toList();
    }

    /**
     * Digital Asset Links: permite que Android abra el enlace de verificación directamente en la app.
     */
    @GetMapping("/.well-known/assetlinks.json")
    public List<Map<String, Object>> assetLinks() {
        return List.of(Map.of(
            "relation", List.of("delegate_permission/common.handle_all_urls"),
            "target", Map.of(
                "namespace", "android_app",
                "package_name", packageName,
                "sha256_cert_fingerprints", fingerprints
            )
        ));
    }

    private static String normalize(String fingerprint) {
        final String hex = fingerprint.replaceAll("[^0-9A-Fa-f]", "").toUpperCase();
        return String.join(":", hex.split("(?<=\\G..)"));
    }
}
