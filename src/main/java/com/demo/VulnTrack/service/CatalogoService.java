package com.demo.VulnTrack.service;

import com.demo.VulnTrack.ActivoEmpresa;
import com.demo.VulnTrack.ActivoEmpresa.*;
import com.demo.VulnTrack.Area;
import com.demo.VulnTrack.Cuenta;
import com.demo.VulnTrack.repository.CatalogoRepository;

import java.util.List;
import java.util.Objects;

public final class CatalogoService {
    private final CatalogoRepository repository;

    public CatalogoService(CatalogoRepository repository) {
        this.repository = Objects.requireNonNull(repository);
    }

    public List<ActivoEmpresa> listar(Categoria categoria) {
        return repository.listar(categoria);
    }

    public List<Instalacion> instalaciones() {
        return repository.instalaciones();
    }

    public void vincularProducto(long swId, Long productoId) {
        repository.vincularProducto(swId, productoId);
    }

    public List<Area> areas() {
        return repository.areas();
    }

    public List<Cuenta> cuentasParaAsociar() {
        return repository.cuentasParaAsociar();
    }

    public void guardarArea(String id, String nombre, Long cuentaId, boolean nueva) {
        if (cuentaId == null || cuentaId <= 0) throw new IllegalArgumentException("Selecciona la cuenta del área.");
        repository.guardarArea(new Area(texto(id, "Código de área", 50, true),
                texto(nombre, "Nombre de área", 150, true), cuentaId, null), nueva);
    }

    public Ficha ficha(long id) {
        return repository.ficha(id);
    }

    public long guardar(ActivoEmpresa activo, Datos datos) {
        if (datos == null) throw new IllegalArgumentException("Completa los datos de la ficha.");
        if (activo.estado() == null || activo.criticidad() == null)
            throw new IllegalArgumentException("Selecciona el estado y la criticidad.");
        Categoria categoria = switch (datos) {
            case Hardware hardware -> Categoria.HARDWARE;
            case Producto producto -> Categoria.SOFTWARE;
            case Informacion informacion -> Categoria.INFORMACION;
            case Persona persona -> Categoria.PERSONA;
            case Servicio servicio -> Categoria.SERVICIO;
        };
        if (categoria != activo.categoria() || (categoria == Categoria.HARDWARE && activo.id() <= 0))
            throw new IllegalArgumentException("La ficha seleccionada debe corresponder a la categoría del activo.");
        ActivoEmpresa validado = categoria == Categoria.HARDWARE ? activo : new ActivoEmpresa(
                activo.id(), categoria, texto(activo.nombre(), "Nombre", 255, true),
                texto(activo.area(), "Área", 150, false), texto(activo.areaId(), "Código de área", 50, false),
                texto(activo.responsable(), "Responsable", 200, false),
                activo.estado(), activo.criticidad());
        Datos detalle = switch (datos) {
            case Hardware hardware -> hardware;
            case Producto producto -> new Producto(requerido(producto.tipo(), "el tipo de software"),
                    texto(producto.fabricante(), "Fabricante", 150, false));
            case Informacion informacion ->
                    new Informacion(requerido(informacion.confidencialidad(), "la confidencialidad"),
                            texto(informacion.ubicacion(), "Ubicación", 255, false));
            case Persona persona -> new Persona(texto(persona.funcion(), "Función", 150, true),
                    texto(persona.contacto(), "Contacto laboral", 200, false), persona.cuentaId());
            case Servicio servicio -> new Servicio(requerido(servicio.modalidad(), "la modalidad"),
                    texto(servicio.proveedor(), "Proveedor", 150, false), texto(servicio.referencia(), "Referencia", 255, false));
        };
        return repository.guardar(validado, detalle);
    }

    public void vincular(ActivoEmpresa origen, TipoRelacion tipo, ActivoEmpresa destino) {
        if (origen.id() == destino.id() || !tipo.admite(origen.categoria(), destino.categoria()))
            throw new IllegalArgumentException("Esa relación no corresponde a las categorías seleccionadas.");
        repository.vincular(origen, tipo, destino);
    }

    public void desvincular(Relacion relacion) {
        repository.desvincular(relacion);
    }

    public void guardarInstalacion(long servicioId, long swId, boolean vincular) {
        repository.guardarInstalacion(servicioId, swId, vincular);
    }

    private static String texto(String valor, String campo, int maximo, boolean obligatorio) {
        String limpio = valor == null ? "" : valor.strip();
        if ((obligatorio && limpio.isEmpty()) || limpio.length() > maximo)
            throw new IllegalArgumentException(campo + (obligatorio ? " requiere entre 1 y " : " admite hasta ")
                    + maximo + " caracteres.");
        return limpio;
    }

    private static <T> T requerido(T valor, String campo) {
        if (valor == null) throw new IllegalArgumentException("Selecciona " + campo + ".");
        return valor;
    }
}
