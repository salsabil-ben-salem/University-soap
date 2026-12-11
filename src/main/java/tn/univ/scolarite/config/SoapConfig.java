package tn.univ.scolarite.config;

import jakarta.xml.ws.Endpoint;
import org.apache.cxf.Bus;
import org.apache.cxf.jaxws.EndpointImpl;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tn.univ.scolarite.soap.ScolariteSoapService;

/** Publie le service SOAP : http://localhost:8080/services/scolarite  (WSDL : ...?wsdl) */
@Configuration
public class SoapConfig {
    @Bean
    public Endpoint scolariteEndpoint(Bus bus, ScolariteSoapService implementor) {
        EndpointImpl endpoint = new EndpointImpl(bus, implementor);
        endpoint.publish("/scolarite");
        return endpoint;
    }
}
