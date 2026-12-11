package pl.agh.to.biuropodrozy.contract;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Sprawdza kształt encji wymagany przez JPA i zasadę, że pozycji umowy nie da się zmienić z zewnątrz
 * (cena jest ustalana raz, przy dodaniu usługi do umowy).
 */
class ContractItemMappingTest {

    @Test
    void hasProtectedNoArgConstructorForJpa() throws NoSuchMethodException {
        Constructor<ContractItem> constructor = ContractItem.class.getDeclaredConstructor();

        assertThat(Modifier.isProtected(constructor.getModifiers())).isTrue();
    }

    @Test
    void persistentFieldsAreNotFinal() {
        List<Field> finalInstanceFields = Arrays.stream(ContractItem.class.getDeclaredFields())
                .filter(field -> !Modifier.isStatic(field.getModifiers()))
                .filter(field -> Modifier.isFinal(field.getModifiers()))
                .toList();

        assertThat(finalInstanceFields).isEmpty();
    }

    @Test
    void publicApiCannotChangeItemFromOutside() {
        List<String> publicMethodsWithArguments = Arrays.stream(ContractItem.class.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()))
                .filter(method -> method.getParameterCount() > 0)
                .map(Method::getName)
                .toList();

        // Ilość zmienia tylko umowa (metoda pakietowa), a ceny nie zmienia nic.
        assertThat(publicMethodsWithArguments).isEmpty();
        assertThat(Arrays.stream(ContractItem.class.getDeclaredMethods()).map(Method::getName))
                .noneMatch(name -> name.startsWith("set") || name.equals("changePrice"));
    }

    @Test
    void contractDoesNotStoreTotalAmount() {
        assertThat(Arrays.stream(TravelContract.class.getDeclaredFields()).map(Field::getName))
                .noneMatch(name -> name.toLowerCase().contains("total"));
    }
}
