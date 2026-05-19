package at.technikum.apicomparison.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "app.seed")
public class SeedProperties {
    private boolean enabled = true;
    private SeedMode mode = SeedMode.DEV;
    private boolean clearBeforeSeed = false;

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public SeedMode getMode() {
        return mode;
    }

    public void setMode(SeedMode mode) {
        this.mode = mode;
    }

    public boolean isClearBeforeSeed() {
        return clearBeforeSeed;
    }

    public void setClearBeforeSeed(boolean clearBeforeSeed) {
        this.clearBeforeSeed = clearBeforeSeed;
    }
}
