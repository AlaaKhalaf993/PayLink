# Adapter + Factory — biller integrations

Where: `com.paylink.billers` (`BillerAdapter`, `BillerAdapters`, `BillerConfig`) with one
package per biller (`aquaco`, `electroco`, `topupnet`).
Owner: Person 3. The payments module only sees `BillerAdapters` and `BillerAdapter`.

## The problem

Three billers, three protocols that share nothing:

- ElectroCo v2: REST with JSON, amounts in piasters, every request signed with HMAC-SHA256.
- AquaCo: SOAP with XML, slow (2 to 4 seconds), and a refusal is a business answer, not an error.
- TopUpNet: REST that answers "accepted" and then calls back later on a separate endpoint.

The payment flow must not know any of that. It needs two questions answered in PayLink's own
language: "what does this customer owe?" and "did the payment go through?".

There is also the eighth hard case: adding a new biller must be integration plus configuration,
and nothing else.

## Code before

The natural first version puts the protocol inside the payment service:

```java
if (billerCode.equals("ELECTROCO")) {
    // build JSON, sign it, POST to /v2/payments, read result
} else if (billerCode.equals("AQUACO")) {
    // build SOAP envelope, POST, parse XML
} else if (billerCode.equals("TOPUPNET")) {
    // POST, then wait for a callback
}
```

Every protocol detail leaks into the module that owns money. A timeout in AquaCo, a signature
bug in ElectroCo and a missing callback in TopUpNet are all edits to the payment service, and
the three of them are tested through the payment flow instead of on their own.

## What was produced, and the critique

The biller integrations were built with AI assistance and logged by their owner: see
`docs/prompt-log.md`, the Person 3 entries from 2026-12-08 onwards, and the two entries from
2026-12-12 that ask for the first green commit of `AquaCoAdapter.pay` and `TopUpNetAdapter.pay`.

The critique that matters is about the boundary between "answer" and "error". The adapter
interface makes that explicit in two different methods:

```java
BillerOutcome pay(BillerPayment payment);   // never throws for a slow or failing biller
BillInfo inquire(BillInquiry inquiry);      // throws BillNotFoundException or BillerUnavailableException
```

A payment that times out is `UNKNOWN`, not an exception, because ElectroCo may have received it
and the money is already held. An inquiry that times out is an exception, because nothing has
moved yet and the customer can simply try again. Getting this backwards is how a system charges
someone twice, so the distinction is in the port, not in each caller.

## Final code

The port:

```java
public interface BillerAdapter {
    BillInfo inquire(BillInquiry inquiry);
    BillerOutcome pay(BillerPayment payment);
}
```

The factory is a map, and adding a biller is one line in it:

```java
@Bean
public BillerAdapters billerAdapters(...) {
    return new BillerAdapters(Map.of(
            new BillerId("AQUACO"), new AquaCoAdapter(aquaCoUrl, timeout),
            new BillerId("ELECTROCO"),
            new ElectroCoAdapter(electroCoUrl, timeout, electroCoSecret),
            new BillerId("TOPUPNET"), new TopUpNetAdapter(topUpNetUrl, timeout)));
}
```

```java
public BillerAdapter forBiller(BillerId billerId) {
    BillerAdapter adapter = adapters.get(billerId);
    if (adapter == null) {
        throw new UnknownBillerException(billerId);
    }
    return adapter;
}
```

## Why this is Adapter + Factory

Adapter: each biller class converts one protocol into the same two PayLink calls, and owns its
own failure mapping. Factory: `BillerAdapters` holds the map from a biller id to its adapter, so
the caller never constructs an adapter and never names a protocol. Hard case 8 is answered by
the map: a new biller is a new class plus one entry in `BillerConfig`, and no change to
`PaymentService`.

## What it costs

The factory is closed over a fixed set at startup, so a biller cannot be added at runtime
without a restart. That is acceptable for this project and is written down as an assumption
rather than hidden. The map also means a typo in a biller code becomes an `UnknownBillerException`
at request time, not at startup: a startup check that the seeded `billers.code` values all have
an adapter would catch it earlier.
