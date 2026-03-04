# Spring Boot Excel Bulk Upload Optimization

Spring Boot 환경에서 엑셀 대량 업로드 성능을 3단계로 최적화한 프로젝트입니다.

## 성능 측정 결과

| 방식 | 100건 | 1,000건 | 10,000건 |
|------|-------|---------|---------|
| Phase 1 - JPA `save()` | 621ms | 6,432ms | 61,184ms |
| Phase 2 - JPA `saveAll()` | 761ms | 6,338ms | 57,913ms |
| Phase 3 - JDBC `batchUpdate()` | 225ms | 1,465ms | 14,056ms |

**10,000건 기준 Phase 1 → Phase 3: 4.4배 향상**

![성능 비교](docs/performance_comparison.png)

---

## 각 방식 비교

### Phase 1 - JPA `save()`
- 행마다 `save()` 호출 → INSERT 1회 → DB에서 PK 반환 → 영속화
- 10,000건 = DB 왕복 **10,000번**

### Phase 2 - JPA `saveAll()`
- 내부적으로 `save()`를 반복 호출하는 구조
- `IDENTITY` 전략 사용 시 **Hibernate가 배치를 자동으로 비활성화**
- 결과적으로 Phase 1과 거의 동일한 성능

> `IDENTITY` 전략은 INSERT 후 DB에서 PK를 받아야 하므로,  
> Hibernate가 배치로 묶지 못하고 건건이 INSERT를 실행한다.

### Phase 3 - JDBC `batchUpdate()`
- JPA/Hibernate 완전히 우회
- PreparedStatement에 500개씩 묶어 한 번에 전송
- 10,000건 = DB 왕복 **20번**
- 영속화 과정 없음 → 메모리 사용량도 감소

> **트레이드오프**: 영속성 컨텍스트를 우회하므로 이후 JPA 조회 시  
> 1차 캐시 불일치 가능 → 필요 시 `entityManager.clear()` 처리 필요

---

## 핵심 정리

| | Phase 1/2 | Phase 3 |
|---|---|---|
| DB 왕복 (10,000건) | 10,000번 | 20번 |
| 영속성 컨텍스트 | 모든 엔티티 영속화 | 우회 |
| 메모리 | 높음 | 낮음 |

---

## 파일 구조

```
src/
├── ExcelImportService.java       # Phase 1/2/3 구현
├── AdminBulkImportController.java
└── ImportResult.java

scripts/
├── generate_test_data.py         # 테스트 데이터 생성
└── benchmark.py                  # 성능 측정 및 차트 생성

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

## API

```
POST /admin/bulk-import/courses/basic   # Phase 1
POST /admin/bulk-import/courses/batch   # Phase 2
POST /admin/bulk-import/courses/jdbc    # Phase 3

Body: form-data, key=file, value=*.xlsx
```
