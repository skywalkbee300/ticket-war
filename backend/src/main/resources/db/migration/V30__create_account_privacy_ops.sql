ALTER TABLE users
  ADD COLUMN IF NOT EXISTS display_name VARCHAR(80),
  ADD COLUMN IF NOT EXISTS phone_number VARCHAR(30),
  ADD COLUMN IF NOT EXISTS status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
  ADD COLUMN IF NOT EXISTS deactivated_at TIMESTAMPTZ,
  ADD COLUMN IF NOT EXISTS deactivation_reason VARCHAR(255);

CREATE INDEX IF NOT EXISTS idx_users_role_status ON users (role, status);
CREATE INDEX IF NOT EXISTS idx_users_status ON users (status);

CREATE TABLE IF NOT EXISTS legal_documents (
  id BIGSERIAL PRIMARY KEY,
  document_type VARCHAR(40) NOT NULL,
  version VARCHAR(40) NOT NULL,
  title VARCHAR(120) NOT NULL,
  summary TEXT,
  required BOOLEAN NOT NULL DEFAULT TRUE,
  active BOOLEAN NOT NULL DEFAULT TRUE,
  effective_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  CONSTRAINT uk_legal_documents_type_version UNIQUE (document_type, version)
);

CREATE TABLE IF NOT EXISTS user_agreement_consents (
  id BIGSERIAL PRIMARY KEY,
  user_id BIGINT NOT NULL REFERENCES users(id),
  document_type VARCHAR(40) NOT NULL,
  version VARCHAR(40) NOT NULL,
  agreed BOOLEAN NOT NULL,
  source VARCHAR(40) NOT NULL,
  agreed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_user_agreement_consents_user_type
  ON user_agreement_consents (user_id, document_type, agreed_at DESC);

INSERT INTO legal_documents (document_type, version, title, summary, required, active)
VALUES
  ('TERMS_OF_SERVICE', '2026-07-v1', '서비스 이용약관', '티켓 예매 서비스 이용 조건과 책임 범위를 정의합니다.', TRUE, TRUE),
  ('PRIVACY_POLICY', '2026-07-v1', '개인정보 처리방침', '개인정보 수집, 이용, 보관, 파기 기준을 정의합니다.', TRUE, TRUE),
  ('MARKETING_NOTICE', '2026-07-v1', '마케팅 정보 수신 동의', '혜택, 이벤트, 취소표 안내 등 선택 알림 수신 기준을 정의합니다.', FALSE, TRUE)
ON CONFLICT (document_type, version) DO NOTHING;
