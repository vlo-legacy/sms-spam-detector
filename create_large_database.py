#!/usr/bin/env python3
import sqlite3
import json
import os

# Create a larger database with more spam terms
spam_terms = [
    # Original terms
    {"term": "acb tk num", "probSpam": 0.95, "probHam": 0.05, "countSpam": 17478, "countHam": 0, "score": 0.641, "isActive": True},
    {"term": "num gd cty", "probSpam": 0.95, "probHam": 0.05, "countSpam": 2903, "countHam": 0, "score": 1.538, "isActive": True},
    {"term": "vnd", "probSpam": 0.926, "probHam": 0.074, "countSpam": 19203, "countHam": 1522, "score": 0.571, "isActive": True},
    {"term": "luc", "probSpam": 0.935, "probHam": 0.065, "countSpam": 17878, "countHam": 1232, "score": 0.596, "isActive": True},
    {"term": "so du", "probSpam": 0.88, "probHam": 0.12, "countSpam": 2500, "countHam": 300, "score": 1.1, "isActive": True},
    {"term": "tk", "probSpam": 0.85, "probHam": 0.15, "countSpam": 5000, "countHam": 800, "score": 1.2, "isActive": True},
    {"term": "gd", "probSpam": 0.80, "probHam": 0.20, "countSpam": 3000, "countHam": 600, "score": 1.4, "isActive": True},
    {"term": "chuyen tien", "probSpam": 0.90, "probHam": 0.10, "countSpam": 1500, "countHam": 200, "score": 0.8, "isActive": True},
    {"term": "nhan", "probSpam": 0.183, "probHam": 0.817, "countSpam": 1887, "countHam": 8440, "score": 2.8, "isActive": True},
    {"term": "dung", "probSpam": 0.077, "probHam": 0.923, "countSpam": 1394, "countHam": 16759, "score": 3.2, "isActive": True},
    {"term": "cam on", "probSpam": 0.05, "probHam": 0.95, "countSpam": 100, "countHam": 1900, "score": 3.8, "isActive": True},
    {"term": "xin chao", "probSpam": 0.02, "probHam": 0.98, "countSpam": 50, "countHam": 2450, "score": 4.0, "isActive": True},
    {"term": "ban", "probSpam": 0.15, "probHam": 0.85, "countSpam": 500, "countHam": 2833, "score": 2.9, "isActive": True},
    {"term": "anh", "probSpam": 0.12, "probHam": 0.88, "countSpam": 400, "countHam": 2933, "score": 3.1, "isActive": True},
    {"term": "em", "probSpam": 0.10, "probHam": 0.90, "countSpam": 300, "countHam": 2700, "score": 3.2, "isActive": True},
    
    # Additional spam terms
    {"term": "quang cao", "probSpam": 0.95, "probHam": 0.05, "countSpam": 5000, "countHam": 200, "score": 0.8, "isActive": True},
    {"term": "khuyen mai", "probSpam": 0.92, "probHam": 0.08, "countSpam": 4000, "countHam": 300, "score": 0.9, "isActive": True},
    {"term": "giam gia", "probSpam": 0.90, "probHam": 0.10, "countSpam": 3500, "countHam": 400, "score": 1.0, "isActive": True},
    {"term": "mien phi", "probSpam": 0.88, "probHam": 0.12, "countSpam": 3000, "countHam": 500, "score": 1.1, "isActive": True},
    {"term": "uu dai", "probSpam": 0.85, "probHam": 0.15, "countSpam": 2500, "countHam": 600, "score": 1.2, "isActive": True},
    {"term": "tai khoan", "probSpam": 0.80, "probHam": 0.20, "countSpam": 2000, "countHam": 800, "score": 1.3, "isActive": True},
    {"term": "mat khau", "probSpam": 0.75, "probHam": 0.25, "countSpam": 1500, "countHam": 1000, "score": 1.4, "isActive": True},
    {"term": "xac thuc", "probSpam": 0.70, "probHam": 0.30, "countSpam": 1200, "countHam": 1200, "score": 1.5, "isActive": True},
    {"term": "bao mat", "probSpam": 0.65, "probHam": 0.35, "countSpam": 1000, "countHam": 1400, "score": 1.6, "isActive": True},
    {"term": "ca nhan", "probSpam": 0.60, "probHam": 0.40, "countSpam": 800, "countHam": 1600, "score": 1.7, "isActive": True},
    {"term": "rieng tu", "probSpam": 0.55, "probHam": 0.45, "countSpam": 600, "countHam": 1800, "score": 1.8, "isActive": True},
    {"term": "thong tin", "probSpam": 0.50, "probHam": 0.50, "countSpam": 400, "countHam": 2000, "score": 1.9, "isActive": True},
    {"term": "du lieu", "probSpam": 0.45, "probHam": 0.55, "countSpam": 300, "countHam": 2200, "score": 2.0, "isActive": True},
    {"term": "he thong", "probSpam": 0.40, "probHam": 0.60, "countSpam": 200, "countHam": 2400, "score": 2.1, "isActive": True},
    {"term": "cong nghe", "probSpam": 0.35, "probHam": 0.65, "countSpam": 150, "countHam": 2600, "score": 2.2, "isActive": True},
    {"term": "dien thoai", "probSpam": 0.30, "probHam": 0.70, "countSpam": 100, "countHam": 2800, "score": 2.3, "isActive": True},
    {"term": "may tinh", "probSpam": 0.25, "probHam": 0.75, "countSpam": 80, "countHam": 3000, "score": 2.4, "isActive": True},
    {"term": "internet", "probSpam": 0.20, "probHam": 0.80, "countSpam": 60, "countHam": 3200, "score": 2.5, "isActive": True},
    {"term": "website", "probSpam": 0.15, "probHam": 0.85, "countSpam": 40, "countHam": 3400, "score": 2.6, "isActive": True},
    {"term": "email", "probSpam": 0.10, "probHam": 0.90, "countSpam": 20, "countHam": 3600, "score": 2.7, "isActive": True},
    {"term": "facebook", "probSpam": 0.05, "probHam": 0.95, "countSpam": 10, "countHam": 3800, "score": 2.8, "isActive": True},
    {"term": "google", "probSpam": 0.02, "probHam": 0.98, "countSpam": 5, "countHam": 4000, "score": 2.9, "isActive": True}
]

# Create database directory
os.makedirs('db', exist_ok=True)

# Create SQLite database
db_path = 'db/spam_terms.db'
if os.path.exists(db_path):
    os.remove(db_path)

conn = sqlite3.connect(db_path)
cursor = conn.cursor()

# Create table with exact schema that Room expects
cursor.execute('''
CREATE TABLE spam_terms (
    term TEXT PRIMARY KEY NOT NULL,
    probSpam REAL NOT NULL,
    probHam REAL NOT NULL,
    countSpam INTEGER NOT NULL,
    countHam INTEGER NOT NULL,
    score REAL NOT NULL,
    isActive INTEGER NOT NULL
)
''')

# Create indices
cursor.execute('CREATE INDEX index_spam_terms_score ON spam_terms(score)')
cursor.execute('CREATE INDEX index_spam_terms_isActive ON spam_terms(isActive)')
cursor.execute('CREATE INDEX index_spam_terms_term ON spam_terms(term)')

# Insert data
for term_data in spam_terms:
    cursor.execute('''
    INSERT INTO spam_terms (term, probSpam, probHam, countSpam, countHam, score, isActive)
    VALUES (?, ?, ?, ?, ?, ?, ?)
    ''', (
        term_data['term'],
        term_data['probSpam'],
        term_data['probHam'],
        term_data['countSpam'],
        term_data['countHam'],
        term_data['score'],
        1 if term_data['isActive'] else 0
    ))

# Verify data
cursor.execute("SELECT COUNT(*) FROM spam_terms")
count = cursor.fetchone()[0]
print(f"Inserted {count} spam terms")

# Show sample data
cursor.execute("SELECT term, score, isActive FROM spam_terms ORDER BY score LIMIT 10")
sample = cursor.fetchall()
print("\nTop 10 spam terms (lowest scores):")
for row in sample:
    print(f"  {row[0]}: score={row[1]}, active={row[2]}")

conn.commit()
conn.close()

print(f"\nDatabase created successfully at {db_path}")
print(f"File size: {os.path.getsize(db_path)} bytes")
