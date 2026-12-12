package com.paylink.notifications;
import java.util.UUID;

/** Port to the accounts module: where to reach the customer. Implemented by accounts in Phase 3. */
public interface AccountContactPort {

 String mobileNumber(UUID accountId);

 String email(UUID accountId);
}