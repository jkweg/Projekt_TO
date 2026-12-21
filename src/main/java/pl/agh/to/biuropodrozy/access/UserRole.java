package pl.agh.to.biuropodrozy.access;

/**
 * Rola użytkownika aplikacji w m2: biuro podróży, księgowość albo wykonawca usług
 * (linia lotnicza, ubezpieczyciel, wypożyczalnia samochodów, lokalna firma wycieczkowa itd.).
 */
public enum UserRole {

    AGENCY("Biuro podróży"),
    ACCOUNTING("Księgowość"),
    PROVIDER("Wykonawca");

    private final String displayName;

    UserRole(String displayName) {
        this.displayName = displayName;
    }

    public String displayName() {
        return displayName;
    }
}
