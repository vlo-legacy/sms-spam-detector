#!/usr/bin/env python3
import sqlite3
import os

# Create database directory if it doesn't exist
os.makedirs('app/src/main/assets/databases', exist_ok=True)

# Remove existing database
db_path = 'app/src/main/assets/databases/spam_terms.db'
if os.path.exists(db_path):
    os.remove(db_path)

# Create new database with correct schema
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

# Insert sample data
sample_data = [
    ('ACB', 0.95, 0.05, 100, 5, 2.94, 1),
    ('TK', 0.90, 0.10, 80, 8, 2.20, 1),
    ('NUM', 0.85, 0.15, 70, 12, 1.73, 1),
    ('nhan', 0.88, 0.12, 75, 9, 1.95, 1),
    ('VND', 0.92, 0.08, 85, 7, 2.44, 1),
    ('luc', 0.80, 0.20, 60, 15, 1.39, 1),
    ('cong', 0.75, 0.25, 50, 17, 1.10, 1),
    ('tien', 0.82, 0.18, 65, 14, 1.51, 1),
    ('chuyen', 0.78, 0.22, 55, 16, 1.25, 1),
    ('khoan', 0.85, 0.15, 70, 12, 1.73, 1),
    ('thanh', 0.80, 0.20, 60, 15, 1.39, 1),
    ('toan', 0.88, 0.12, 75, 9, 1.95, 1),
    ('ngan', 0.90, 0.10, 80, 8, 2.20, 1),
    ('hang', 0.85, 0.15, 70, 12, 1.73, 1),
    ('ACB TK', 0.98, 0.02, 95, 2, 3.89, 1)
]

cursor.executemany('''
INSERT INTO spam_terms (term, probSpam, probHam, countSpam, countHam, score, isActive)
VALUES (?, ?, ?, ?, ?, ?, ?)
''', sample_data)

# Verify schema
cursor.execute("PRAGMA table_info(spam_terms)")
schema = cursor.fetchall()
print("Database schema:")
for col in schema:
    print(f"  {col[1]}: {col[2]} {'NOT NULL' if col[3] else 'NULL'} {'PRIMARY KEY' if col[5] else ''}")

# Verify data
cursor.execute("SELECT COUNT(*) FROM spam_terms")
count = cursor.fetchone()[0]
print(f"\nInserted {count} spam terms")

conn.commit()
conn.close()

print(f"\nDatabase created successfully at {db_path}")
