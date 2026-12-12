package com.paylink.notifications;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
* Stand-in for the accounts module until it exposes the contact port.
* Replace this with the real implementation when accounts is ready.
*/
@Component
public class StubAccountContactPort implements AccountContactPort {

@Override
public String mobileNumber(UUID accountId) {
return "+20 100 000 0000";
}

@Override
public String email(UUID accountId) {
return "customer@example.com";
}
}