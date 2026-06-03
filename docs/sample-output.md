# Sample API Output

Real responses from a running local instance. All data is synthetic.

---

## Health check

```
GET /actuator/health
```

```json
{
  "status": "UP",
  "components": {
    "db": {
      "status": "UP",
      "details": {
        "database": "PostgreSQL",
        "validationQuery": "isValid()"
      }
    },
    "diskSpace": {
      "status": "UP",
      "details": {
        "total": 510712082432,
        "free": 44157075456,
        "threshold": 10485760
      }
    },
    "ping": { "status": "UP" }
  }
}
```

---

## Partner registration + login

```
POST /partners
```

```json
{
  "id": 1,
  "name": "Marriott Hotels International",
  "email": "ops@marriott.example.com",
  "type": "SUPPLIER",
  "status": "ACTIVE",
  "createdAt": "2026-06-02T14:23:11.432Z"
}
```

```
POST /auth/login
```

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIiwidHlwZSI6IlNVUFBMSUVSIiwiZW1haWwiOiJvcHNAbWFycmlvdHQuZXhhbXBsZS5jb20iLCJpYXQiOjE3NDg4NzM3OTEsImV4cCI6MTc0ODk2MDE5MX0.signature",
  "partnerId": 1,
  "partnerType": "SUPPLIER"
}
```

---

## Property + inventory setup

```
POST /properties/1/room-types → POST /room-types/1/rate-plans → PUT /rate-plans/1/inventory
```

After pushing 5 rooms at £180/night for 3 nights, the buyer search returns:

```
GET /inventory/search?city=London&checkIn=2026-09-01&checkOut=2026-09-03
```

```json
[
  {
    "ratePlanId": 1,
    "ratePlanName": "Flexible Rate",
    "cancellationPolicy": "FLEXIBLE",
    "mealPlan": "ROOM_ONLY",
    "roomTypeId": 1,
    "roomTypeName": "Deluxe King",
    "propertyId": 1,
    "propertyName": "Marriott London Park Lane",
    "city": "London",
    "country": "UK",
    "starRating": 5,
    "totalRate": 360.00,
    "nights": 2,
    "availableRooms": 5
  }
]
```

---

## Booking lifecycle

```
POST /bookings  (2 rooms × 2 nights × £180 = £720)
```

```json
{
  "id": 1,
  "reference": "BK-A1B2C3D4E5F6",
  "buyerPartnerId": 2,
  "ratePlanId": 1,
  "propertyName": "Marriott London Park Lane",
  "roomTypeName": "Deluxe King",
  "ratePlanName": "Flexible Rate",
  "checkIn": "2026-09-01",
  "checkOut": "2026-09-03",
  "roomsBooked": 2,
  "totalRate": 720.00,
  "status": "CREATED",
  "createdAt": "2026-06-02T14:25:33.891Z"
}
```

```
PUT /bookings/1/confirm
```

```json
{
  "id": 1,
  "reference": "BK-A1B2C3D4E5F6",
  "status": "CONFIRMED",
  ...
}
```

After confirmation, `GET /inventory/search` for the same dates shows `availableRooms: 3` (5 − 2 booked).

---

## Error responses

**409 Conflict — insufficient inventory:**
```json
{
  "status": 409,
  "error": "Conflict",
  "message": "Only 1 rooms available on 2026-09-01",
  "path": "/bookings",
  "timestamp": "2026-06-02T14:31:00.123Z"
}
```

**403 Forbidden — no active contract:**
```json
{
  "status": 403,
  "error": "Forbidden",
  "message": "No active contract with this supplier. Contact the hotel to establish a contract.",
  "path": "/bookings",
  "timestamp": "2026-06-02T14:32:00.456Z"
}
```

**422 Unprocessable Entity — invalid status transition:**
```json
{
  "status": 422,
  "error": "Unprocessable Entity",
  "message": "Cannot transition booking from CANCELLED to CONFIRMED",
  "path": "/bookings/1/confirm",
  "timestamp": "2026-06-02T14:33:00.789Z"
}
```

---

## Prometheus metrics sample

```
GET /actuator/prometheus
```

```
# HELP hotel_bookings_total
# TYPE hotel_bookings_total counter
hotel_bookings_total{event="created"} 14.0
hotel_bookings_total{event="confirmed"} 11.0
hotel_bookings_total{event="cancelled"} 3.0

# HELP jvm_memory_used_bytes
# TYPE jvm_memory_used_bytes gauge
jvm_memory_used_bytes{area="heap"} 1.45234944E8

# HELP http_server_requests_seconds
# TYPE http_server_requests_seconds summary
http_server_requests_seconds_count{method="POST",status="201",uri="/bookings"} 14.0
http_server_requests_seconds_sum{method="POST",status="201",uri="/bookings"} 1.423
```
