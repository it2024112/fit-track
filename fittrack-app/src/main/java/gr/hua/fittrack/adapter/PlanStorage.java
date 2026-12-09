package gr.hua.fittrack.adapter;

import gr.hua.fittrack.exception.FileStorageException;
import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.InputStream;

// Η μόνη κλάση που μιλά με το MinIO: αποθηκεύει, διαβάζει και σβήνει τα αρχεία των πλάνων.
// Το MinIO δεν είναι προσβάσιμο από έξω· τα αρχεία τα δίνει μόνο η εφαρμογή, αφού ελέγξει σε ποιον ανήκουν.
@Component
public class PlanStorage {

    private static final Logger log = LoggerFactory.getLogger(PlanStorage.class);

    private final MinioClient client;
    private final String bucket;
    private volatile boolean bucketReady = false;

    public PlanStorage(@Value("${fittrack.minio.endpoint}") String endpoint,
                       @Value("${fittrack.minio.access-key}") String accessKey,
                       @Value("${fittrack.minio.secret-key}") String secretKey,
                       @Value("${fittrack.minio.bucket}") String bucket) {
        this.client = MinioClient.builder()
                .endpoint(endpoint)
                .credentials(accessKey, secretKey)
                .build();
        this.bucket = bucket;
    }

    // Αποθηκεύει το αρχείο με το δοσμένο κλειδί.
    public void save(String objectKey, byte[] content, String contentType) {
        try {
            ensureBucket();
            client.putObject(PutObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectKey)
                    .stream(new ByteArrayInputStream(content), content.length, -1)
                    .contentType(contentType)
                    .build());
        } catch (Exception e) {
            throw new FileStorageException("Δεν μπορέσαμε να αποθηκεύσουμε το αρχείο.", e);
        }
    }

    // Διαβάζει ολόκληρο το αρχείο (τα πλάνα είναι έως 5 MB).
    public byte[] load(String objectKey) {
        try (InputStream in = client.getObject(GetObjectArgs.builder()
                .bucket(bucket)
                .object(objectKey)
                .build())) {
            return in.readAllBytes();
        } catch (Exception e) {
            throw new FileStorageException("Δεν μπορέσαμε να διαβάσουμε το αρχείο.", e);
        }
    }

    // Σβήνει το αρχείο. Αν αποτύχει, το γράφουμε μόνο στα logs (δεν σταματάμε τη ροή).
    public void delete(String objectKey) {
        try {
            client.removeObject(RemoveObjectArgs.builder()
                    .bucket(bucket)
                    .object(objectKey)
                    .build());
        } catch (Exception e) {
            log.warn("Δεν σβήστηκε το αρχείο {} από το MinIO", objectKey, e);
        }
    }

    // Την πρώτη φορά φτιάχνει το bucket, αν δεν υπάρχει.
    private void ensureBucket() throws Exception {
        if (bucketReady) {
            return;
        }
        boolean exists = client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build());
        if (!exists) {
            client.makeBucket(MakeBucketArgs.builder().bucket(bucket).build());
        }
        bucketReady = true;
    }
}