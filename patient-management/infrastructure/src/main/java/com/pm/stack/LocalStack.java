package com.pm.stack;

import java.util.*;
import software.amazon.awscdk.App;
import software.amazon.awscdk.AppProps;
import software.amazon.awscdk.Stack;
import software.amazon.awscdk.StackProps;
import software.amazon.awscdk.BootstraplessSynthesizer;
import software.amazon.awscdk.Duration;
import software.amazon.awscdk.RemovalPolicy;
import software.amazon.awscdk.CfnOutput;
import software.amazon.awscdk.CfnParameter;
import software.amazon.awscdk.services.ec2.Vpc;
import software.amazon.awscdk.services.ec2.InstanceClass;
import software.amazon.awscdk.services.ec2.InstanceSize;
import software.amazon.awscdk.services.ec2.InstanceType;
import software.amazon.awscdk.services.ec2.ISubnet;
import software.amazon.awscdk.services.ecs.*;
import software.amazon.awscdk.services.ecs.patterns.ApplicationLoadBalancedFargateService;
import software.amazon.awscdk.services.elasticloadbalancingv2.HealthCheck;
import software.amazon.awscdk.services.logs.LogGroup;
import software.amazon.awscdk.services.logs.RetentionDays;
import software.amazon.awscdk.services.msk.CfnCluster;
import software.amazon.awscdk.services.rds.DatabaseInstance;
import software.amazon.awscdk.services.rds.DatabaseInstanceEngine;
import software.amazon.awscdk.services.rds.Credentials;
import software.amazon.awscdk.services.rds.PostgresEngineVersion;
import software.amazon.awscdk.services.rds.PostgresInstanceEngineProps;

// Emulator-only topology. Never deploy this stack to a real account.
public class LocalStack extends Stack {
    private final Vpc network;
    private final Cluster cluster;
    public static void main(String[] args) {
        var app = new App(AppProps.builder().outdir("./cdk.out").build());
        new LocalStack(app);
        app.synth();
    }
    LocalStack(App app) {
        super(app,"localstack",StackProps.builder().synthesizer(new BootstraplessSynthesizer()).build());
        network = Vpc.Builder.create(this,"PatientManagementVPC").maxAzs(2).build();
        var authDb = database("AuthDB","authdb");
        var patients = database("PatientDB","patientdb");
        var msk = CfnCluster.Builder.create(this,"Msk").clusterName("kafka-cluster")
            .kafkaVersion("2.8.0").numberOfBrokerNodes(1)
            .brokerNodeGroupInfo(CfnCluster.BrokerNodeGroupInfoProperty.builder()
                .instanceType("kafka.m5.xlarge").brokerAzDistribution("DEFAULT")
                .clientSubnets(network.getPrivateSubnets().stream().map(ISubnet::getSubnetId).toList())
                .build()).build();
        CfnOutput.Builder.create(this,"KafkaArn").value(msk.getRef()).build();
        cluster = Cluster.Builder.create(this,"PatientManagementCluster").vpc(network)
            .defaultCloudMapNamespace(CloudMapNamespaceOptions.builder().name("patient-management.local").build())
            .build();
        var jwt = CfnParameter.Builder.create(this,"JwtKey").type("String").noEcho(true).build();
        var brokers = CfnParameter.Builder.create(this,"Brokers").type("String")
            .defaultValue("localhost.localstack.cloud:4510,localhost.localstack.cloud:4511,localhost.localstack.cloud:4512").build();
        var auth = service("auth-service",task("auth-service", List.of(4005),
            Map.of("JWT_SECRET",jwt.getValueAsString()),authDb,"authdb"));
        auth.getNode().addDependency(authDb);
        var billing = service("billing-service",task("billing-service",List.of(4001,9001),Map.of(),null,null));
        var analytics = service("analytics-service",task("analytics-service",List.of(4002),
            Map.of("SPRING_KAFKA_BOOTSTRAP_SERVERS",brokers.getValueAsString()),null,null));
        analytics.getNode().addDependency(msk);
        var patient = service("patient-service",task("patient-service",List.of(4000),
            Map.of("BILLING_SERVICE_ADDRESS","host.docker.internal","BILLING_SERVICE_GRPC_PORT","9001",
                "SPRING_KAFKA_BOOTSTRAP_SERVERS",brokers.getValueAsString()),patients,"patientdb"));
        patient.getNode().addDependency(patients,billing,msk);
        var front = task("api-gateway",List.of(4004),
            Map.of("SPRING_PROFILES_ACTIVE","prod","AUTH_SERVICE_URL","http://host.docker.internal:4005"),null,null);
        var lb = ApplicationLoadBalancedFargateService.Builder.create(this,"Front")
            .cluster(cluster).taskDefinition(front).serviceName("api-gateway").desiredCount(1)
            .listenerPort(4004).healthCheckGracePeriod(Duration.seconds(60)).build();
        lb.getTargetGroup().configureHealthCheck(HealthCheck.builder().path("/ready").build());
        CfnOutput.Builder.create(this,"GatewayDns").value(lb.getLoadBalancer().getLoadBalancerDnsName()).build();
    }
    private DatabaseInstance database(String id, String dbName) {
        return DatabaseInstance.Builder.create(this,id).vpc(network).databaseName(dbName)
            .engine(DatabaseInstanceEngine.postgres(PostgresInstanceEngineProps.builder()
                .version(PostgresEngineVersion.VER_17_2).build()))
            .instanceType(InstanceType.of(InstanceClass.BURSTABLE2,InstanceSize.MICRO))
            .allocatedStorage(20).credentials(Credentials.fromGeneratedSecret("admin_user"))
            .removalPolicy(RemovalPolicy.DESTROY).build();
    }
    private FargateTaskDefinition task(String name, List<Integer> ports, Map<String,String> overrides,
                                        DatabaseInstance db, String dbName) {
        var task = FargateTaskDefinition.Builder.create(this,name+"Task").cpu(256).memoryLimitMiB(512).build();
        var group = LogGroup.Builder.create(this,name+"Logs").logGroupName("/ecs/"+name)
            .retention(RetentionDays.ONE_DAY).removalPolicy(RemovalPolicy.DESTROY).build();
        var env = new HashMap<>(overrides);
        if (db != null) {
            env.put("SPRING_DATASOURCE_URL","jdbc:postgresql://"+db.getDbInstanceEndpointAddress()
                +":"+db.getDbInstanceEndpointPort()+"/"+dbName);
            env.put("SPRING_DATASOURCE_USERNAME","admin_user");
            env.put("SPRING_DATASOURCE_PASSWORD",Objects.requireNonNull(db.getSecret())
                .secretValueFromJson("password").unsafeUnwrap());
            env.put("SPRING_DATASOURCE_HIKARI_INITIALIZATION_FAIL_TIMEOUT","60000");
        }
        task.addContainer(name,ContainerDefinitionOptions.builder().image(ContainerImage.fromRegistry(name+":latest"))
            .environment(env).logging(LogDriver.awsLogs(AwsLogDriverProps.builder().logGroup(group).streamPrefix(name).build()))
            .portMappings(ports.stream().map(p -> PortMapping.builder().containerPort(p).hostPort(p)
                .protocol(Protocol.TCP).build()).toList()).build());
        return task;
    }
    private FargateService service(String name,FargateTaskDefinition task) {
        return FargateService.Builder.create(this,name+"Service").cluster(cluster).serviceName(name)
            .taskDefinition(task).desiredCount(1).assignPublicIp(false).build();
    }
}
