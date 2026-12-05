package pl.agh.to.biuropodrozy.agency;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pl.agh.to.biuropodrozy.common.EntityInUseException;
import pl.agh.to.biuropodrozy.common.NotFoundException;

/**
 * Operacje na biurach podróży. Każda operacja zmieniająca dane działa w osobnej transakcji.
 */
@Service
@Transactional(readOnly = true)
public class TravelAgencyService {

    private final TravelAgencyRepository agencies;

    public TravelAgencyService(TravelAgencyRepository agencies) {
        this.agencies = agencies;
    }

    public List<TravelAgency> findAll() {
        return agencies.findAllByOrderByNameAscIdAsc();
    }

    public TravelAgency get(Long id) {
        return agencies.findById(id)
                .orElseThrow(() -> new NotFoundException("Biuro podróży", id));
    }

    @Transactional
    public TravelAgency create(String name) {
        return agencies.save(new TravelAgency(name));
    }

    @Transactional
    public TravelAgency rename(Long id, String newName) {
        TravelAgency agency = get(id);
        agency.rename(newName);
        return agency;
    }

    /**
     * Usuwa biuro, jeśli nie zawarło żadnej umowy. Biuro z umowami zostaje, a komunikat podaje ich numery.
     */
    @Transactional
    public void delete(Long id) {
        TravelAgency agency = get(id);
        List<String> contractNumbers = agencies.findNumbersOfContractsWithAgency(id);
        if (!contractNumbers.isEmpty()) {
            throw new EntityInUseException("biuro „" + agency.getName() + "”", contractNumbers);
        }
        agencies.delete(agency);
    }
}
