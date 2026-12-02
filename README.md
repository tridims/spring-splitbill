# Split Bill API

A Spring Boot REST API for tracking shared group expenses and calculating settlements.

## Features

- Create expense groups with participants and inspect group details.
- Record expenses with `EQUAL`, `EXACT`, or `PERCENTAGE` split rules.
- Compute net participant balances and calculate settlement transfers.
- Use `BigDecimal` arithmetic.
- Persist data with Spring Data JPA and an in-memory H2 database.
- Expose a runtime-computed service charge summary based on the configured GitHub username.

## Build & Run

### Docker

Build the multi-stage image and start the service on port `4110`:

```bash
docker build -t split-bill-api .
docker run -p 4110:4110 -e APP_GITHUB_USERNAME=tridims split-bill-api
```

### Local development with mise

Requires [mise](https://mise.jdx.dev/); Java 21 and Maven 3.9 are pinned in `mise.toml`.

```bash
mise install
mise run deps
mise run run
mise run test
```

## API Endpoints

The API listens on `http://localhost:4110`. And there are swagger ui running on `http://localhost:4110/swagger-ui.html` and a [demo script](./demo.sh).

### 1. Create a group

```bash
curl -s -X POST http://localhost:4110/api/v1/groups \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Weekend Trip",
    "participants": ["Alice", "Bob", "Charlie"]
  }'
```

Save the returned group ID and participant IDs for the next requests:

```bash
GROUP_ID="<group-uuid>"
ALICE_ID="<alice-uuid>"
BOB_ID="<bob-uuid>"
CHARLIE_ID="<charlie-uuid>"
```

### 2. Get group details

```bash
curl -s http://localhost:4110/api/v1/groups/$GROUP_ID
```

### 3. Add an expense

**Equal split** (omit `splits` to split across all group participants, or pass specific `participant_id` entries):

```bash
curl -s -X POST http://localhost:4110/api/v1/groups/$GROUP_ID/expenses \
  -H "Content-Type: application/json" \
  -d "{
    \"description\": \"Dinner\",
    \"amount\": 100.00,
    \"paid_by\": \"$ALICE_ID\",
    \"split_type\": \"EQUAL\"
  }"
```

**Exact split** (entry amounts must sum to the expense amount):

```bash
curl -s -X POST http://localhost:4110/api/v1/groups/$GROUP_ID/expenses \
  -H "Content-Type: application/json" \
  -d "{
    \"description\": \"Snacks\",
    \"amount\": 45.00,
    \"paid_by\": \"$BOB_ID\",
    \"split_type\": \"EXACT\",
    \"splits\": [
      {\"participant_id\": \"$ALICE_ID\", \"amount\": 15.00},
      {\"participant_id\": \"$BOB_ID\", \"amount\": 20.00},
      {\"participant_id\": \"$CHARLIE_ID\", \"amount\": 10.00}
    ]
  }"
```

**Percentage split** (percentages must sum to `100`):

```bash
curl -s -X POST http://localhost:4110/api/v1/groups/$GROUP_ID/expenses \
  -H "Content-Type: application/json" \
  -d "{
    \"description\": \"Hotel\",
    \"amount\": 200.00,
    \"paid_by\": \"$CHARLIE_ID\",
    \"split_type\": \"PERCENTAGE\",
    \"splits\": [
      {\"participant_id\": \"$ALICE_ID\", \"percentage\": 50},
      {\"participant_id\": \"$BOB_ID\", \"percentage\": 30},
      {\"participant_id\": \"$CHARLIE_ID\", \"percentage\": 20}
    ]
  }"
```

### 4. List group expenses

```bash
curl -s http://localhost:4110/api/v1/groups/$GROUP_ID/expenses
```

### 5. Get group settlement

```bash
curl -s http://localhost:4110/api/v1/groups/$GROUP_ID/settlement
```

## Personalization (Service Charge)

**GitHub username:** `tridims`

The lowercase ASCII sum of the username is `116 + 114 + 105 + 100 + 105 + 109 + 115 = 764`, so:

- `service_charge_pct = 764 % 10 = 4` (4%)
- `service_charge_amount = 4% of total group expenses`

For example, `total_expenses = 345.00` returns `service_charge_amount = 13.80`, and `total_expenses = 385.00` returns `service_charge_amount = 15.40`.

Both fields are computed at runtime from `app.personalization.github-username` (default `tridims`, override with `APP_GITHUB_USERNAME`); the percentage is not hardcoded. The service charge is informational only and does not change participant balances or settlement transfers.

## Hardest Design Decision

- Splitting the money equally. For example 10 divided by three is 3.33. One person must get 3.34 so that there are no missing value. Design that I decided in this project are: limiting the currency used to have max two decimal points. This suits both rupiah and dollar because they both have two decimal points. And choosing random person to own the remainder.
- The settlement algorithm. I am using a popular algorithm called greedy debt simplification algorithm. it is fast and produces at most n-1 transfers, but it does not always find the absolute minimum. But for this usecase, the groups are small and a simple, so the most perfect solution is not needed.