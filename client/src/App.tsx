import { useQuery } from '@tanstack/react-query';
import { fetchHealth } from './api/health';
import './App.css';

function App() {
  const {
    data,
    isPending,
    isError,
    error,
    refetch,
  } = useQuery({
    queryKey: ['health'],
    queryFn: fetchHealth,
  });

  return (
    <main className="app">
      <h1>Comments & Mentions</h1>

      <p>Frontend initialization</p>

      <section className="health-card">
        <h2>Backend Health</h2>

        {isPending && <p>Checking backend...</p>}

        {isError && (
          <p className="status-down">
            {error.message}
          </p>
        )}

        {data && !isError && (
          <p
            className={
              data.status === 'UP'
                ? 'status-up'
                : 'status-down'
            }
          >
            Status: {data.status}
          </p>
        )}

        <button onClick={() => refetch()}>
          Refresh Health
        </button>
      </section>
    </main>
  );
}

export default App;