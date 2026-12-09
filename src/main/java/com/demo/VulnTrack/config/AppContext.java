package com.demo.VulnTrack.config;

import com.demo.VulnTrack.InventarioController;
import com.demo.VulnTrack.LoginController;
import com.demo.VulnTrack.SoftwaresController;
import com.demo.VulnTrack.TicketsController;
import com.demo.VulnTrack.VulnerabilidadesController;
import com.demo.VulnTrack.repository.ActivoRepository;
import com.demo.VulnTrack.repository.AutenticacionRepository;
import com.demo.VulnTrack.repository.AuditoriaRepository;
import com.demo.VulnTrack.repository.CatalogoRepository;
import com.demo.VulnTrack.repository.CorreccionRepository;
import com.demo.VulnTrack.repository.CuentaRepository;
import com.demo.VulnTrack.repository.ISoftwareRepository;
import com.demo.VulnTrack.repository.IVulnerabilidadRepository;
import com.demo.VulnTrack.repository.SeguridadRepository;
import com.demo.VulnTrack.repository.SoftwareRepository;
import com.demo.VulnTrack.repository.TicketRepository;
import com.demo.VulnTrack.repository.VulnerabilidadRepository;
import com.demo.VulnTrack.service.AutenticacionService;
import com.demo.VulnTrack.service.CatalogoService;
import com.demo.VulnTrack.service.CorreccionService;
import com.demo.VulnTrack.service.CuentaService;
import com.demo.VulnTrack.service.IAutenticacionService;
import com.demo.VulnTrack.service.ICorreccionService;
import com.demo.VulnTrack.service.ICuentaService;
import com.demo.VulnTrack.service.IInventarioService;
import com.demo.VulnTrack.service.ISoftwareService;
import com.demo.VulnTrack.service.ITicketService;
import com.demo.VulnTrack.service.IVulnerabilidadService;
import com.demo.VulnTrack.service.InventarioService;
import com.demo.VulnTrack.service.SoftwareService;
import com.demo.VulnTrack.service.TicketService;
import com.demo.VulnTrack.service.VulnerabilidadService;


/**
 * Contenedor de inyección de dependencias: config → repository → service → controller.
 */
public class AppContext {
    private static AppContext instance;
    private final DatabaseConfig dbConfig;
    private final ISoftwareRepository softwareRepository;
    private final IVulnerabilidadRepository vulnerabilidadRepository;
    private final SeguridadRepository seguridadRepository;
    private final IInventarioService inventarioService;
    private final ISoftwareService softwareService;
    private final IVulnerabilidadService vulnerabilidadService;
    private final IAutenticacionService autenticacionService;
    private final ICuentaService cuentaService;
    private final ITicketService ticketService;
    private final ICorreccionService correccionService;
    private final CatalogoService catalogoService;
    private final AuditoriaRepository auditoriaRepository;

    private AppContext() {
        dbConfig = new DatabaseConfig();
        softwareRepository = new SoftwareRepository(dbConfig);
        vulnerabilidadRepository = new VulnerabilidadRepository(dbConfig);
        seguridadRepository = new SeguridadRepository(dbConfig);
        inventarioService = new InventarioService(new ActivoRepository(dbConfig));
        softwareService = new SoftwareService(softwareRepository);
        vulnerabilidadService = new VulnerabilidadService(vulnerabilidadRepository);
        autenticacionService = new AutenticacionService(new AutenticacionRepository(dbConfig));
        cuentaService = new CuentaService(new CuentaRepository(dbConfig));
        ticketService = new TicketService(new TicketRepository(dbConfig));
        correccionService = new CorreccionService(new CorreccionRepository(dbConfig));
        catalogoService = new CatalogoService(new CatalogoRepository(dbConfig));
        auditoriaRepository = new AuditoriaRepository(dbConfig);
    }

    public static AppContext getInstance() {
        if (instance == null) instance = new AppContext();
        return instance;
    }

    public Object getController(Class<?> type) {
        if (type == LoginController.class) return new LoginController(autenticacionService);
        if (type == InventarioController.class) return new InventarioController(inventarioService);
        if (type == SoftwaresController.class) return new SoftwaresController(softwareService);
        if (type == VulnerabilidadesController.class) return new VulnerabilidadesController(vulnerabilidadService);
        if (type == TicketsController.class) return new TicketsController(ticketService);
        try {
            return type.getDeclaredConstructor().newInstance();
        } catch (Exception ex) {
            throw new RuntimeException("No se pudo crear el controlador: " + type.getName(), ex);
        }
    }

    public DatabaseConfig getDatabaseConfig() {
        return dbConfig;
    }

    public ISoftwareRepository getSoftwareRepository() {
        return softwareRepository;
    }

    public IVulnerabilidadRepository getVulnerabilidadRepository() {
        return vulnerabilidadRepository;
    }

    public SeguridadRepository getSeguridadRepository() {
        return seguridadRepository;
    }

    public IInventarioService getInventarioService() {
        return inventarioService;
    }

    public ISoftwareService getSoftwareService() {
        return softwareService;
    }

    public IVulnerabilidadService getVulnerabilidadService() {
        return vulnerabilidadService;
    }

    public IAutenticacionService getAutenticacionService() {
        return autenticacionService;
    }

    public ICuentaService getCuentaService() {
        return cuentaService;
    }

    public ITicketService getTicketService() {
        return ticketService;
    }

    public ICorreccionService getCorreccionService() {
        return correccionService;
    }

    public CatalogoService getCatalogoService() {
        return catalogoService;
    }

    public AuditoriaRepository getAuditoriaRepository() {
        return auditoriaRepository;
    }

    public ISoftwareService getSoftwareService(ISoftwareRepository repository) {
        return repository == softwareRepository ? softwareService : new SoftwareService(repository);
    }

    public IVulnerabilidadService getVulnerabilidadService(IVulnerabilidadRepository repository) {
        return repository == vulnerabilidadRepository ? vulnerabilidadService : new VulnerabilidadService(repository);
    }

    public void destroy() {
        dbConfig.close();
    }
}
