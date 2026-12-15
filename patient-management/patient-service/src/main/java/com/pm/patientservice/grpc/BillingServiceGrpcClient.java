package com.pm.patientservice.grpc;

import billing.*;
import io.grpc.*;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import java.util.concurrent.TimeUnit;
import org.slf4j.LoggerFactory;

@Service
public class BillingServiceGrpcClient {
    private final ManagedChannel channel;
    private final BillingServiceGrpc.BillingServiceBlockingStub stub;

    public BillingServiceGrpcClient(@Value("${billing.service.address:localhost}") String host,
                                    @Value("${billing.service.grpc.port:9001}") int port) {
        channel = ManagedChannelBuilder.forAddress(host, port).usePlaintext().build();
        stub = BillingServiceGrpc.newBlockingStub(channel);
    }
    public BillingResponse createBillingAccount(String id, String name, String email) {
        var req = BillingRequest.newBuilder().setPatientId(id).setEmail(email).setName(name).build();
        var reply = stub.withDeadlineAfter(10, TimeUnit.SECONDS).createBillingAccount(req);
        LoggerFactory.getLogger(getClass()).info("Billing replied {} patientId={}", reply.getStatus(), id);
        return reply;
    }
    @PreDestroy public void stop() { channel.shutdown(); }
}
