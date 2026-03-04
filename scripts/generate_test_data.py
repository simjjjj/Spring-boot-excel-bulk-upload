"""
테스트용 엑셀 데이터 생성 스크립트
pip install pandas openpyxl
"""
import pandas as pd

categories = ['드론', '창업', 'AI', '환경']
instructors = ['김철수', '이영희', '박민수', '최지훈']
difficulties = ['초급', '중급', '고급']
durations = ['3주', '4주', '6주', '8주']

def generate(count, filename):
    data = [{
        'title': f'강의 {i}: {categories[i % len(categories)]} 과정',
        'description': f'강의 {i} 상세 설명',
        'category': categories[i % len(categories)],
        'instructor': instructors[i % len(instructors)],
        'difficulty': difficulties[i % len(difficulties)],
        'duration': durations[i % len(durations)],
        'thumbnail': f'/thumbnails/course-{i}.jpg'
    } for i in range(1, count + 1)]

    pd.DataFrame(data).to_excel(filename, index=False)
    print(f'✅ {filename} ({count}건) 생성 완료')

generate(100,   'test_courses_100.xlsx')
generate(1000,  'test_courses_1000.xlsx')
generate(10000, 'test_courses_10000.xlsx')
