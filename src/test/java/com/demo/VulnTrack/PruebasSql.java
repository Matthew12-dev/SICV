package com.demo.VulnTrack;
final class PruebasSql {
 private PruebasSql(){}
 static void limpiarActivo(long id,long tecnico)throws Exception{
  if(id<=0)return;
  String sql="SET QUOTED_IDENTIFIER ON; EXEC sys.sp_set_session_context @key=N'CuentaId',@value="+tecnico+"; SET XACT_ABORT ON; BEGIN TRAN; DECLARE @h TABLE(Id BIGINT); DECLARE @v TABLE(Id BIGINT); DECLARE @t TABLE(Id BIGINT); INSERT @h SELECT h.Id FROM dbo.Hallazgo h JOIN dbo.Software s ON s.SwId=h.SwId WHERE s.ActivoId="+id+"; INSERT @v SELECT DISTINCT VulnerabilidadId FROM dbo.Hallazgo WHERE Id IN(SELECT Id FROM @h); INSERT @t SELECT Id FROM dbo.Ticket WHERE HallazgoId IN(SELECT Id FROM @h); DELETE e FROM dbo.EvidenciaTicket e JOIN dbo.InformeMitigacion i ON i.Id=e.InformeId WHERE i.TicketId IN(SELECT Id FROM @t); DELETE dbo.InformeMitigacion WHERE TicketId IN(SELECT Id FROM @t); DELETE dbo.HistorialTicket WHERE TicketId IN(SELECT Id FROM @t); DELETE dbo.Correccion WHERE HallazgoId IN(SELECT Id FROM @h); DELETE dbo.Ticket WHERE Id IN(SELECT Id FROM @t); DELETE dbo.Hallazgo WHERE Id IN(SELECT Id FROM @h); DELETE dbo.Software WHERE ActivoId="+id+"; DELETE dbo.Inventario WHERE Id="+id+"; DELETE dbo.Vulnerabilidad WHERE Id IN(SELECT Id FROM @v) AND NOT EXISTS(SELECT 1 FROM dbo.Hallazgo h WHERE h.VulnerabilidadId=dbo.Vulnerabilidad.Id); COMMIT;";
  ejecutar(sql);
 }
 static void limpiarCuenta(long id)throws Exception{if(id>0)ejecutar("SET QUOTED_IDENTIFIER ON; DELETE dbo.CuentaArea WHERE CuentaId="+id+"; DELETE dbo.Cuenta WHERE Id="+id+";");}
 private static void ejecutar(String sql) throws Exception {
  String base;
  try (var conexion = new com.demo.VulnTrack.config.DatabaseConfig().getConnection()) {
   base = conexion.getCatalog();
  }
  String servidor = System.getenv().getOrDefault("VULNTRACK_SQL_ADMIN_SERVER", "lpc:.\\CIB02SQLSERVER");
  Process proceso = new ProcessBuilder("sqlcmd", "-S", servidor, "-E", "-C", "-b",
    "-d", base, "-Q", sql).redirectErrorStream(true).start();
  String salida = new String(proceso.getInputStream().readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
  if (proceso.waitFor() != 0) {
   throw new AssertionError("No se pudieron limpiar los datos de prueba: " + salida);
  }
 }
}
