package com.pm.billingservice.grpc;

import billing.*;
import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;
import org.slf4j.LoggerFactory;

@GrpcService
public class BillingGrpcService extends BillingServiceGrpc.BillingServiceImplBase {
    @Override
    public void createBillingAccount(BillingRequest input, StreamObserver<BillingResponse> out) {
        LoggerFactory.getLogger(getClass()).info("Billing simulation patientId={}", input.getPatientId());
        out.onNext(BillingResponse.newBuilder().setAccountId("12345").setStatus("ACTIVE").build());
        out.onCompleted();
    }
}
