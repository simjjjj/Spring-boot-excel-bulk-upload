# Spring Boot Excel Bulk Upload Optimization

Spring Boot 환경에서 엑셀 대량 업로드 성능을 3단계로 최적화한 프로젝트입니다.

---

## 문제 인식

날리자쿠 드론 교육 플랫폼에서 관리자가 강의 데이터를 등록할 때 건건이 수동 입력해야 했습니다.
수백 건 이상의 데이터를 등록해야 하는 상황에서 엑셀 대량 업로드 기능이 필요했고,
단순하게 구현하면 대용량 처리 시 성능 문제가 발생할 것이 예상되었습니다.

---

## 원인 분석

### Phase 1 - JPA `save()` 단건 저장의 문제

```java
for (Row row : sheet) {
    courseRepository.save(parseRow(row)); // 매 row마다 INSERT 1회
}
```

- 행마다 `save()` 호출 → INSERT 실행 → DB에서 PK 반환 → 영속화
- 10,000건 기준 DB 왕복 **10,000번** 발생
- 매 저장마다 커넥션 획득/반납 반복

### Phase 2 - `saveAll()`이 기대만큼 빠르지 않은 이유

```java
courseRepository.saveAll(batch); // 배치로 묶었지만...
```

`saveAll()`은 내부적으로 `save()`를 반복 호출하는 구조입니다.
여기서 핵심 문제는 **PK 생성 전략**입니다.

```java
@GeneratedValue(strategy = GenerationType.IDENTITY) // AUTO_INCREMENT
private Long id;
```

`IDENTITY` 전략은 INSERT를 실행해야만 DB에서 PK를 받을 수 있습니다.
Hibernate는 이를 감지하고 **배치 INSERT를 자동으로 비활성화**합니다.
`application.yml`에 `batch_size: 20`을 설정해도 이 경우엔 무효화됩니다.

결과적으로 Phase 1과 거의 동일한 성능이 나왔습니다.

---

## 해결 방안

### Phase 3 - JDBC `batchUpdate()`로 JPA 우회

```java
jdbcTemplate.batchUpdate(sql, batch, 500, (ps, course) -> {
    ps.setString(1, course.getTitle());
    // ...
});
```

- JPA/Hibernate를 완전히 우회하여 IDENTITY 전략 제약에서 벗어남
- PreparedStatement에 500개씩 묶어 `executeBatch()` 한 번에 전송
- 10,000건 기준 DB 왕복 **20번**으로 감소
- 영속화 과정 없음 → 메모리 사용량도 감소

**트레이드오프**
영속성 컨텍스트를 우회하므로 이후 같은 트랜잭션에서 JPA로 조회 시 1차 캐시 불일치가 발생할 수 있습니다.
필요 시 `entityManager.flush()` + `entityManager.clear()` 처리가 필요합니다.

---

## 결과

![성능 비교](docs/performance_comparison.png)

| 방식 | 100건 | 1,000건 | 10,000건 |
|------|-------|---------|---------|
| Phase 1 - JPA `save()` | 621ms | 6,432ms | 61,184ms |
| Phase 2 - JPA `saveAll()` | 761ms | 6,338ms | 57,913ms |
| Phase 3 - JDBC `batchUpdate()` | 225ms | 1,465ms | **14,056ms** |

**10,000건 기준 Phase 1 대비 4.4배 향상**

| 관점 | Phase 1 / 2 | Phase 3 |
|------|-------------|---------|
| DB 왕복 (10,000건) | 10,000번 | 20번 |
| 커넥션 획득 | 매 save마다 | 배치 단위 1번 |
| 영속성 컨텍스트 | 모든 엔티티 영속화 | 우회 |

---

## 회고

`saveAll()`을 쓰면 당연히 빠를 것이라 생각했지만, 실제로는 Phase 1과 거의 차이가 없었습니다.
원인을 파고들면서 `IDENTITY` 전략이 Hibernate의 배치 INSERT를 비활성화한다는 것을 알게 되었고,
JPA가 편의성을 제공하는 대신 내부적으로 어떤 동작을 하는지 이해하는 것이 중요하다는 것을 느꼈습니다.

또한 JDBC로 우회할 경우 영속성 컨텍스트 정합성 문제가 생길 수 있다는 트레이드오프도 인지하게 되었습니다.
성능 최적화는 단순히 빠른 코드를 작성하는 것이 아니라, 각 방식의 동작 원리와 트레이드오프를 이해하고 선택하는 과정임을 배웠습니다.

---

## 파일 구조

```
src/
├── ExcelImportService.java        # Phase 1/2/3 구현
├── AdminBulkImportController.java # REST API
└── ImportResult.java              # 응답 DTO

scripts/
├── generate_test_data.py          # 테스트 데이터 생성
└── benchmark.py                   # 성능 측정 및 차트 생성

docs/
└── performance_comparison.png
```

## 의존성

```xml
<dependency>
    <groupId>org.apache.poi</groupId>
    <artifactId>poi-ooxml</artifactId>
    <version>5.2.5</version>
</dependency>
<dependency>
    <groupId>commons-io</groupId>
    <artifactId>commons-io</artifactId>
    <version>2.15.1</version>
</dependency>
```
