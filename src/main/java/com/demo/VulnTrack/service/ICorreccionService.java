package com.demo.VulnTrack.service;

import java.util.*;

import com.demo.VulnTrack.service.CorreccionService.Propuesta;

public interface ICorreccionService {
    void proponer(long hallazgo, String texto);

    List<Propuesta> listar(long hallazgo);

    void resolver(long hallazgo, long id, String resolucion);
}
