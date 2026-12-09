package com.demo.VulnTrack;

import java.io.IOException;

@FunctionalInterface
public interface CveClient {
    ResultadoCve consultar(String cve) throws IOException, InterruptedException;
}
