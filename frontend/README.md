# UPB Unify — frontend

Student community for Universitatea Politehnica din București. Talks to the Spring Boot API in `backend/`.

Built with React, Tailwind CSS, and Axios.

## Local development

1. Start the backend on `http://localhost:8080`.
2. From this folder:

```bash
npm install
npm run dev
```

The Vite proxy forwards API calls to the backend, so you do not need `VITE_API_BASE_URL` locally.

## Netlify

The repository includes Netlify configuration for the `frontend` base directory, `npm run build`, and the `dist` publish directory. Set `VITE_API_BASE_URL` in Netlify to your public Spring Boot API origin, for example `https://your-api.example.com`.
